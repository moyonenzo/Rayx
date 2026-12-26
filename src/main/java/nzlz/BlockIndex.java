package nzlz;

import java.util.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Client thread only. Empty matches are cached too, until a block or chunk changes. */
final class BlockIndex {
    static final class Matches {
        final AABB bounds;
        final LevelChunkSection section;
        final BitSet positions = new BitSet();
        private List<Veins.Run<Block>> runs;
        Matches(SectionPos key, LevelChunkSection section) {
            this.section = section;
            bounds = new AABB(key.minBlockX(), key.minBlockY(), key.minBlockZ(),
                key.minBlockX() + 16, key.minBlockY() + 16, key.minBlockZ() + 16);
        }

        void addRuns(Veins<Block> veins) {
            if (positions.isEmpty()) return;
            if (runs == null) {
                runs = new ArrayList<>();
                for (int n = positions.nextSetBit(0); n >= 0; n = positions.nextSetBit(n + 1)) {
                    int x = n & 15, y = n >>> 8, z = (n >>> 4) & 15;
                    Block type = section.getBlockState(x, y, z).getBlock();
                    while ((n & 15) != 15 && positions.get(n + 1)
                        && section.getBlockState((n & 15) + 1, y, z).getBlock() == type) n++;
                    runs.add(new Veins.Run<>(type, (int)bounds.minX + x, (int)bounds.minX + (n & 15),
                        (int)bounds.minY + y, (int)bounds.minZ + z));
                }
            }
            runs.forEach(veins::add);
        }
    }

    private final Map<SectionPos, Matches> cache = new HashMap<>();
    private final ArrayDeque<SectionPos> pending = new ArrayDeque<>();
    private Map<Block, Integer> colors = Map.of();
    private ClientLevel level;
    private BlockPos origin;
    private int range;
    private Vec3 groupedAt;
    private Veins<Block> veins;
    private List<Veins.Group<Block>> groups = List.of();

    List<Veins.Group<Block>> groups(ClientLevel current) {
        return current == level && groupedAt != null ? groups : List.of();
    }

    /** Walk only the cells under the crosshair, ignoring unselected terrain.
     * Membership already enforces the player's range, even in third person. */
    Veins.Group<Block> targeted(ClientLevel current, Vec3 from, Vec3 direction) {
        if (groups(current).isEmpty()) return null;
        Vec3 to = from.add(direction.scale(from.distanceTo(groupedAt) + range + 1));
        return BlockGetter.traverseBlocks(from, to, veins, (index, pos) -> {
            var group = index.groupAt(pos.getX(), pos.getY(), pos.getZ());
            if (group == null) return null;
            var matches = cache.get(SectionPos.of(pos));
            if (matches == null) return null;
            var state = matches.section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
            if (state.getBlock() != group.type()) return null;
            var shape = state.getShape(current, pos);
            // Same fallback as NeonRenderer for a block with no outline.
            return shape.isEmpty() || shape.clip(from, to, pos) != null ? group : null;
        }, ignored -> null);
    }

    int active() { return colors.size(); }
    int color(Block block) { return colors.getOrDefault(block, -1); }
    Collection<Matches> sections(ClientLevel current) {
        return current == level ? cache.values() : List.of();
    }
    void select(Map<Block, Integer> colors, int range) {
        if (!this.colors.keySet().equals(colors.keySet())) clear();
        if (range != this.range) {
            origin = null;
            groupedAt = null;
        }
        this.range = range;
        this.colors = colors;
    }
    void clear() {
        cache.clear();
        pending.clear();
        groups = List.of();
        veins = null;
        groupedAt = null;
        level = null;
        origin = null;
    }
    void chunkChanged(ClientLevel world, LevelChunk chunk) {
        if (world != level) return;
        var pos = chunk.getPos();
        for (int y = world.getMinSectionY(); y <= world.getMaxSectionY(); y++) {
            Matches removed = cache.remove(SectionPos.of(pos, y));
            if (removed != null && !removed.positions.isEmpty()) groupedAt = null;
        }
        origin = null;
    }
    void changed(ClientLevel world, BlockPos pos, BlockState state) {
        if (level != world) return;
        Matches matches = cache.get(SectionPos.of(pos));
        if (matches == null) return; // still pending or outside the active sphere
        int index = (pos.getX() & 15) | ((pos.getZ() & 15) << 4) | ((pos.getY() & 15) << 8);
        boolean selected = colors.containsKey(state.getBlock());
        if (!selected && !matches.positions.get(index)) return;
        matches.positions.set(index, selected);
        matches.runs = null;
        groupedAt = null;
    }

    void tick(ClientLevel world, Vec3 center) {
        BlockPos player = BlockPos.containing(center);
        if (level != world) {
            clear();
            level = world;
        }
        if (!player.equals(origin)) plan(player);
        long deadline = System.nanoTime() + 1_500_000L;
        for (int i = 0; i < 16 && !pending.isEmpty() && System.nanoTime() < deadline; i++) {
            SectionPos key = pending.removeFirst();
            LevelChunk chunk = world.getChunkSource().getChunk(key.x(), key.z(), ChunkStatus.FULL, false);
            if (chunk == null) continue;
            LevelChunkSection section = chunk.getSection(world.getSectionIndexFromSectionY(key.y()));
            Matches matches = new Matches(key, section);
            cache.put(key, matches);
            if (section.hasOnlyAir() || !section.maybeHas(s -> colors.containsKey(s.getBlock()))) continue;
            for (int n = 0; n < 4096; n++) {
                BlockState state = section.getBlockState(n & 15, n >>> 8, (n >>> 4) & 15);
                if (colors.containsKey(state.getBlock())) matches.positions.set(n);
            }
            if (!matches.positions.isEmpty()) groupedAt = null;
        }
        if (!center.equals(groupedAt)) {
            veins = new Veins<Block>(center.x, center.y, center.z, range);
            for (var matches : cache.values()) matches.addRuns(veins);
            groups = veins.groups();
            groupedAt = center;
        }
    }

    private int distance(SectionPos section) {
        int x = origin.getX(), y = origin.getY(), z = origin.getZ();
        int dx = x - Math.clamp(x, section.minBlockX(), section.maxBlockX());
        int dy = y - Math.clamp(y, section.minBlockY(), section.maxBlockY());
        int dz = z - Math.clamp(z, section.minBlockZ(), section.maxBlockZ());
        return dx * dx + dy * dy + dz * dz;
    }

    private void plan(BlockPos player) {
        origin = player.immutable();
        pending.clear();
        int r = range + 1;
        cache.keySet().removeIf(key -> distance(key) > r * r);
        int bottom = Math.max(level.getMinSectionY(), (player.getY() - r) >> 4);
        int top = Math.min(level.getMaxSectionY(), (player.getY() + r) >> 4);
        List<SectionPos> missing = new ArrayList<>();
        for (int x = (player.getX() - r) >> 4; x <= (player.getX() + r) >> 4; x++) {
            for (int z = (player.getZ() - r) >> 4; z <= (player.getZ() + r) >> 4; z++) {
                if (level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) == null) continue;
                for (int y = bottom; y <= top; y++) {
                    SectionPos key = SectionPos.of(x, y, z);
                    if (distance(key) <= r * r && !cache.containsKey(key)) missing.add(key);
                }
            }
        }
        missing.sort(Comparator.comparingInt(this::distance));
        pending.addAll(missing);
    }
}
