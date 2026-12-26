package nzlz;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Connected components of equal block types, using horizontal runs instead
 * of allocating a node for every single block in a dense section. */
public final class Veins<T> {
    public record Run<T>(T type, int x0, int x1, int y, int z) {}
    public record Group<T>(T type, int count, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    private static final class Node<T> {
        final T type;
        final int left, right;
        Node<T> parent = this;
        Group<T> group;
        int count, minX, minY, minZ, maxX, maxY, maxZ;

        Node(T type, int x0, int x1, int y, int z) {
            this.type = type;
            left = minX = x0;
            right = maxX = x1;
            minY = maxY = y;
            minZ = maxZ = z;
            count = x1 - x0 + 1;
        }
        Node<T> root() {
            Node<T> n = this;
            while (n.parent != n) {
                n.parent = n.parent.parent;
                n = n.parent;
            }
            return n;
        }
        void join(Node<T> other) {
            if (!type.equals(other.type)) return;
            Node<T> a = root(), b = other.root();
            if (a == b) return;
            if (a.count < b.count) {
                Node<T> temp = a;
                a = b;
                b = temp;
            }
            b.parent = a;
            a.count += b.count;
            a.minX = Math.min(a.minX, b.minX);
            a.maxX = Math.max(a.maxX, b.maxX);
            a.minY = Math.min(a.minY, b.minY);
            a.maxY = Math.max(a.maxY, b.maxY);
            a.minZ = Math.min(a.minZ, b.minZ);
            a.maxZ = Math.max(a.maxZ, b.maxZ);
        }
    }

    private final Long2ObjectOpenHashMap<List<Node<T>>> rows = new Long2ObjectOpenHashMap<>();
    private final double px, py, pz, radiusSq;

    public Veins(double x, double y, double z, int range) {
        px = x;
        py = y;
        pz = z;
        radiusSq = range * range;
    }

    private static long key(int y, int z) {
        return ((long)y << 32) | (z & 0xFFFFFFFFL);
    }

    /** Runs must be disjoint. Clip them to the same center-of-block sphere as the renderer. */
    public void add(Run<T> run) {
        double dy = run.y + .5 - py, dz = run.z + .5 - pz;
        double remaining = radiusSq - dy * dy - dz * dz;
        if (remaining < 0) return;
        double dx = Math.sqrt(remaining);
        int start = Math.max(run.x0, (int)Math.ceil(px - .5 - dx));
        int end = Math.min(run.x1, (int)Math.floor(px - .5 + dx));
        if (end < start) return;
        rows.computeIfAbsent(key(run.y, run.z), ignored -> new ArrayList<>())
            .add(new Node<>(run.type, start, end, run.y, run.z));
    }

    private void connect(List<Node<T>> row, int y, int z) {
        var other = rows.get(key(y, z));
        if (other == null) return;
        int first = 0;
        for (Node<T> n : row) {
            while (first < other.size() && other.get(first).right < n.left - 1) first++;
            for (int j = first; j < other.size() && other.get(j).left <= n.right + 1; j++)
                n.join(other.get(j));
        }
    }

    public List<Group<T>> groups() {
        for (var row : rows.values()) {
            row.sort(Comparator.comparingInt(n -> n.left));
            for (int i = 1; i < row.size(); i++) {
                Node<T> previous = row.get(i - 1), current = row.get(i);
                if (previous.right + 1 == current.left) previous.join(current);
            }
        }
        // Every pair of neighboring rows is visited once, even across chunks.
        for (var entry : rows.long2ObjectEntrySet()) {
            int y = (int)(entry.getLongKey() >> 32), z = (int)entry.getLongKey();
            var row = entry.getValue();
            connect(row, y, z - 1);
            for (int dz = -1; dz <= 1; dz++) connect(row, y - 1, z + dz);
        }
        var groups = new ArrayList<Group<T>>();
        for (var row : rows.values()) {
            for (var n : row) {
                if (n.parent != n) continue;
                n.group = new Group<>(n.type, n.count, n.minX, n.minY, n.minZ, n.maxX, n.maxY, n.maxZ);
                groups.add(n.group);
            }
        }
        return groups;
    }

    /** After groups(), look up actual membership in the sorted runs, including
     * holes and separate veins inside another vein's bounding box. */
    public Group<T> groupAt(int x, int y, int z) {
        var row = rows.get(key(y, z));
        if (row == null) return null;
        int lo = 0, hi = row.size() - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            Node<T> run = row.get(mid);
            if (x < run.left) hi = mid - 1;
            else if (x > run.right) lo = mid + 1;
            else return run.root().group;
        }
        return null;
    }
}
