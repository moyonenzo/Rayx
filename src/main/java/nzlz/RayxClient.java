package nzlz;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RayxClient implements ClientModInitializer {
    public static final String VERSION = /*$ mod_version*/ "0.1.0";
    public static final String MINECRAFT = /*$ minecraft*/ "26.4.1";
    static final Logger LOG = LoggerFactory.getLogger("Rayx");
    static final BlockIndex INDEX = new BlockIndex();
    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rayx.json");
    static Preferences config;
    static boolean enabled;
    static Shortcut toggle, menu;

    @Override public void onInitializeClient() {
        try {
            config = Preferences.load(FILE);
        } catch (IOException e) {
            LOG.error("Cannot read {}", FILE, e);
            config = new Preferences();
        }
        KeyMapping.Category category = KeyMapping.Category.register(id("main"));
        toggle = new Shortcut("toggle", InputConstants.KEY_X, category);
        menu = new Shortcut("menu", InputConstants.KEY_G, category);
        ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> reset());
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> INDEX.clear());
        ClientChunkEvents.CHUNK_LOAD.register(INDEX::chunkChanged);
        ClientChunkEvents.CHUNK_UNLOAD.register(INDEX::chunkChanged);
        ClientTickEvents.END_CLIENT_TICK.register(RayxClient::tick);
        NeonRenderer.register();
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("rayx", path); }
    static Component tr(String key, Object... args) { return Component.translatable("rayx." + key, args); }

    static Block resolve(String name) {
        Identifier id = Identifier.tryParse(name);
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) return null;
        Block block = BuiltInRegistries.BLOCK.getValue(id);
        return block == null || block.defaultBlockState().isAir() ? null : block;
    }

    public static void changed(ClientLevel world, BlockPos pos, BlockState state) {
        INDEX.changed(world, pos, state);
    }

    private static void reset() {
        enabled = false;
        INDEX.clear();
        refresh();
    }
    static void refresh() {
        Map<Block, Integer> colors = new IdentityHashMap<>();
        config.blocks().forEach((name, entry) -> {
            Block block = resolve(name);
            if (block != null && entry.enabled()) colors.put(block, entry.color());
        });
        INDEX.select(colors, config.range());
    }
    static void save() {
        try {
            config.save(FILE);
        } catch (IOException error) {
            LOG.error("Cannot save {}", FILE, error);
            notifyPlayer(Minecraft.getInstance(), tr("save_failed"));
        }
    }

    //? if >=26.3 {
    static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYBOARD;
    //? } else {
    /*static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYSYM;
    *///? }

    //? if >=26.2 {
    static Screen screen(Minecraft mc) { return mc.gui.screen(); }
    private static boolean overlayOpen(Minecraft mc) { return mc.gui.overlay() != null; }
    private static void openMenu(Minecraft mc) { mc.gui.setScreen(new RayxScreen()); }
    private static void notifyPlayer(Minecraft mc, Component text) { mc.gui.hud.setOverlayMessage(text, false); }
    //? } else {
    /*static Screen screen(Minecraft mc) { return mc.screen; }
    private static boolean overlayOpen(Minecraft mc) { return mc.getOverlay() != null; }
    private static void openMenu(Minecraft mc) { mc.setScreen(new RayxScreen()); }
    private static void notifyPlayer(Minecraft mc, Component text) { mc.gui.setOverlayMessage(text, false); }
    *///? }

    private static void tick(Minecraft client) {
        int presses = toggle.drain();
        int open = menu.drain();
        if (client.player == null || client.level == null) return;
        if (screen(client) == null && !overlayOpen(client)) {
            if ((presses & 1) != 0) {
                enabled = !enabled;
                INDEX.clear();
                Component message = tr(enabled ? "on" : "off");
                if (enabled && INDEX.active() == 0) {
                    message = tr("empty_hint", menu.getTranslatedKeyMessage());
                }
                notifyPlayer(client, message);
            }
            if (open > 0) openMenu(client);
        }
        if (enabled && INDEX.active() != 0) INDEX.tick(client.level, client.player.position());
    }

    /** Count rising edges, including a press and release between two client ticks. */
    static final class Shortcut extends KeyMapping {
        private int presses;
        Shortcut(String name, int key, Category category) {
            super("key.rayx." + name, KEYBOARD, key, category);
            KeyMappingHelper.registerKeyMapping(this);
        }
        @Override public void setDown(boolean down) {
            if (down && !isDown()) presses++;
            super.setDown(down);
        }
        @Override protected void release() {
            super.release();
            presses = 0;
        }
        int drain() {
            boolean clicked = consumeClick();
            while (consumeClick()) { /* discard OS repeats */ }
            int result = clicked ? presses : 0;
            presses = 0;
            return result;
        }
    }
}
