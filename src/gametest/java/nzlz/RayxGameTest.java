package nzlz;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.level.Level;
import static nzlz.RayxClient.*;

public final class RayxGameTest implements FabricClientGameTest {
    private static final String ORE = "minecraft:diamond_ore";
    private static final String DEEP = "minecraft:deepslate_diamond_ore";

    private static final int CYAN = 0x00E5FF, PURPLE = 0xB388FF, PINK = 0xFF598B;
    private record Marker(int x, int y, int width, int color) {}

    // Identify the colored underline, its dark background and center pointer.
    // A long horizontal wireframe edge on its own must not count as a badge.
    private static java.util.List<Marker> badges(Path screenshot) {
        try {
            var image = ImageIO.read(screenshot.toFile());
            var result = new java.util.ArrayList<Marker>();
            for (int y = 1; y < image.getHeight() * 2 / 3; y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int color = image.getRGB(x, y) & 0xFFFFFF;
                    if (color != CYAN && color != PURPLE && color != PINK) continue;
                    int start = x;
                    while (x+1 < image.getWidth() && (image.getRGB(x+1, y) & 0xFFFFFF) == color) x++;
                    if (x-start < 29 || (image.getRGB(start+2, y-1) & 0xFFFFFF) == color) continue;
                    if ((image.getRGB((start+x)/2, y+2) & 0xFFFFFF) != color) continue;
                    if ((image.getRGB(start+2, y+2) & 0xFFFFFF) == color) continue;
                    if ((image.getRGB(start+2, y-1) & 255) < 60)
                        result.add(new Marker(start, y, x-start+1, color));
                }
            }
            return result;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static Marker marker(Path screenshot) {
        var matches = badges(screenshot);
        check(matches.size() == 1 && matches.getFirst().color == CYAN,
            "expected one cyan badge in " + screenshot + ", found " + matches);
        return matches.getFirst();
    }

    private static Path aim(ClientGameTestContext c, float yaw, float pitch, String name, int expected) {
        c.getInput().lookAt(yaw, pitch);
        c.waitTicks(3);
        Path screenshot = c.takeScreenshot(name);
        var matches = badges(screenshot);
        LOG.info("RAYX AIM {} {}", name, matches);
        check(expected == 0 ? matches.isEmpty() : matches.size() == 1 && matches.getFirst().color == expected,
            "wrong target in " + screenshot + ": " + matches);
        return screenshot;
    }

    private static void checkBadge(ClientGameTestContext c, Path screenshot, int count) {
        int scale = c.computeOnClient(mc -> mc.getWindow().getGuiScale());
        int expected = c.computeOnClient(mc -> 19 + mc.font.width("x" + count));
        Marker badge = marker(screenshot);
        check(badge.width == expected * scale, "incorrect width for x" + count);
        check(VeinLabels.countText(count).equals("x" + count), "missing x prefix");
        try {
            var image = ImageIO.read(screenshot.toFile());
            int iconLeft = 16 * scale, iconRight = -1;
            boolean prefix = false, number = false;
            for (int y = badge.y - 15 * scale; y < badge.y; y++) {
                for (int x = 0; x < badge.width; x++) {
                    int rgb = image.getRGB(badge.x + x, y);
                    int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
                    if (x < 16 * scale && Math.max(r, Math.max(g, b)) > 65) {
                        iconLeft = Math.min(iconLeft, x);
                        iconRight = Math.max(iconRight, x);
                    } else if (r > 220 && g > 220 && b > 220) {
                        if (x < 22 * scale) prefix = true;
                        else number = true;
                    }
                }
            }
            int width = iconRight - iconLeft + 1;
            check(width >= 8 * scale && width <= 12 * scale, "incorrect ore icon width " + width);
            check(prefix && number, "missing prefix or number on screen");
            LOG.info("RAYX BADGE x{} icon={}px scale={} width={}px", count, width, scale, badge.width);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void slowRotation(ClientGameTestContext c) {
        Marker first = null, previous = null;
        int maximum = 0;
        var samples = new java.util.ArrayList<Marker>();
        for (int i = 0; i <= 16; i++) {
            c.getInput().lookAt(-14f + .10f * i, .10f * i);
            c.waitTicks(2);
            Marker m = marker(c.takeScreenshot("pan-" + i));
            if (first == null) first = m;
            if (previous != null) {
                maximum = Math.max(maximum, Math.max(Math.abs(m.x - previous.x), Math.abs(m.y - previous.y)));
            }
            samples.add(m);
            previous = m;
        }
        LOG.info("RAYX PAN max={} px, samples={}", maximum, samples);
        check(Math.abs(previous.x - first.x) >= 7 && Math.abs(previous.y - first.y) >= 7, "badge failed to follow camera");
        check(maximum <= 1, "badge moved by " + maximum + " pixels during a subpixel camera step");
        c.getInput().lookAt(-14f, 0f);
        c.waitTicks(2);
    }

    private static void strafe(ClientGameTestContext c) {
        var input = c.getInput();
        int start = marker(c.takeScreenshot("walk-start")).x;
        int end = start;
        int scale = c.computeOnClient(mc -> mc.getWindow().getGuiScale());
        double maxError = 0;
        input.holdKey(options -> options.keyRight);
        try {
            for (int i = 0; i < 6; i++) {
                c.waitTick();
                Path path = c.takeScreenshot("walk-" + i);
                Marker badge = marker(path);
                end = badge.x;
                var image = ImageIO.read(path.toFile());
                int left = image.getWidth(), right = -1;
                // Below the badge's pointer only the ore outline is cyan.
                for (int y = badge.y + 4 * scale; y < image.getHeight() * 2/3; y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int rgb = image.getRGB(x, y);
                        if ((rgb >> 16 & 255) < 70 && (rgb >> 8 & 255) > 160 && (rgb & 255) > 200) {
                            left = Math.min(left, x);
                            right = Math.max(right, x);
                        }
                    }
                }
                check(right > left, "missing outline while walking");
                double mid = badge.x + (badge.width - 1) / 2.0;
                maxError = Math.max(maxError, Math.abs(mid - (left + right) * .5));
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            input.releaseKey(options -> options.keyRight);
        }
        LOG.info("RAYX WALK travel={} px, maximum center error={} px", Math.abs(end - start), maxError);
        check(Math.abs(end - start) > 15 && maxError <= 2, "badge drifted while walking");
        c.waitTicks(8);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static int hits(ClientGameTestContext c) {
        return c.computeOnClient(mc -> INDEX.sections(mc.level).stream().mapToInt(s -> s.positions.cardinality()).sum());
    }

    private static void counts(ClientGameTestContext c, Integer... expected) {
        var counts = c.computeOnClient(mc -> INDEX.groups(mc.level).stream()
            .map(group -> group.count()).sorted().toList());
        check(counts.equals(java.util.List.of(expected)), "vein sizes " + counts + " expected " + java.util.List.of(expected));
    }

    // Sample the opaque wall outside the veins. A non-transparent layer clear
    // would replace the wall with black even if the group counts are correct.
    private static void checkWall(Path screenshot) {
        try {
            var image = ImageIO.read(screenshot.toFile());
            int bright = 0;
            for (int x = 20; x < 100; x++)
                for (int y = 40; y < 120; y++)
                    if ((image.getRGB(x,y) & 255) > 10) bright++;
            check(bright > 5000, "wall hidden by glow pass");
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void click(ClientGameTestContext c, String label, int index) {
        c.runOnClient(mc -> screen(mc).children().stream()
            .filter(Button.class::isInstance).map(Button.class::cast)
            .filter(b -> b.getMessage().getString().equals(label))
            .skip(index).findFirst().orElseThrow(() -> new AssertionError(label))
            .onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)));
    }

    private static void text(ClientGameTestContext c, String text) {
        c.runOnClient(mc -> ((EditBox)screen(mc).getFocused()).setValue(""));
        c.getInput().typeChars(text);
    }

    private static String timing(ClientGameTestContext c) {
        c.waitTicks(40);
        long[] times = new long[100];
        int frames = 0;
        for (int i = 0; i < times.length; i++) {
            c.waitTick();
            times[i] = c.computeOnClient(mc -> mc.getFrameTimeNs());
            frames += c.computeOnClient(mc -> mc.getFps());
        }
        java.util.Arrays.sort(times);
        return "median " + times[50] / 1e6 + " ms, p95 " + times[94] / 1e6 + " ms, fps " + frames / 100.0;
    }

    @Override public void runTest(ClientGameTestContext c) {
        var paths = FabricLoader.getInstance().getModContainer("rayx").orElseThrow().getOrigin().getPaths();
        LOG.info("RAYX JAR {}", paths);
        check(paths.size() == 1 && paths.getFirst().toString().endsWith(".jar"), "Rayx JAR expected");
        var input = c.getInput();
        try (var world = c.worldBuilder().create()) {
            var server = world.getServer();
            //? if >=26.2 {
            var link = world.getConnection();
            Runnable sync = link::waitForClientboundPackets;
            //? } else {
            /*var link = world.getClientLevel();
            Runnable sync = () -> c.waitTicks(3);
            *///? }
            link.waitForChunksDownload();
            server.runCommand("fill -10 149 -10 10 149 12 minecraft:smooth_stone");
            server.runCommand("tp @a 0.5 150 0.5 0 0");
            server.runCommand("fill -6 150 4 6 155 6 minecraft:stone");
            server.runCommand("setblock 2 151 8 minecraft:diamond_ore");
            server.runCommand("setblock -2 151 8 minecraft:deepslate_diamond_ore");
            server.runCommand("setblock 0 151 8 minecraft:iron_ore");
            sync.run();
            link.waitForChunksRender();
            input.lookAt(0f, 0f);
            c.runOnClient(mc -> {
                check(!enabled, "Rayx active on join");
                mc.getLanguageManager().setSelected("fr_fr");
                mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
                if (Boolean.getBoolean("rayx.restart")) {
                    check(config.blocks().size() == 1 && config.blocks().get(ORE).color() == 0x00E5FF, "restart config");
                    check(toggle.saveString().equals(KEYBOARD.getOrCreate(InputConstants.KEY_K).getName()), "toggle restart");
                    check(menu.saveString().equals(KEYBOARD.getOrCreate(InputConstants.KEY_J).getName()), "menu restart");
                    LOG.info("RAYX RESTART OK");
                    return;
                }
                toggle.setKey(toggle.getDefaultKey());
                menu.setKey(menu.getDefaultKey());
                KeyMapping.resetMapping();
                config = new Preferences();
                refresh();
            });
            if (Boolean.getBoolean("rayx.restart")) {
                input.pressKey(InputConstants.KEY_J);
                c.waitForScreen(RayxScreen.class);
                c.takeScreenshot("restart");
                input.pressKey(InputConstants.KEY_ESCAPE);
                return;
            }
            input.pressKey(menu);
            c.waitForScreen(RayxScreen.class);
            c.takeScreenshot("01-empty");
            c.clickScreenButton("rayx.add");
            input.pressKey(InputConstants.KEY_G);
            input.pressKey(InputConstants.KEY_X);
            input.typeChars("xg");
            c.runOnClient(mc -> check(!enabled && screen(mc) instanceof RayxScreen, "bound keys in search"));
            text(c, "DIAMANT");
            c.takeScreenshot("02-catalog");
            c.clickScreenButton("block.minecraft.diamond_ore");
            c.clickScreenButton("block.minecraft.deepslate_diamond_ore");
            text(c, "diamond_ore");
            c.clickScreenButton("block.minecraft.diamond_ore");
            c.clickScreenButton("rayx.selection");
            c.takeScreenshot("03-selection");
            c.clickScreenButton("rayx.display");
            c.takeScreenshot("04-display");
            input.pressKey(InputConstants.KEY_ESCAPE);
            c.waitForScreen(null);
            c.runOnClient(mc -> {
                check(config.blocks().size() == 2, "wrong list size");
                check(config.blocks().get(ORE).color() == 0x00E5FF, "cyan");
                check(config.blocks().get(DEEP).color() == 0xB388FF, "purple");
            });
            c.waitTicks(48);
            c.takeScreenshot("05-off");
            input.holdKeyFor(toggle, 10);
            c.waitTicks(16);
            check(hits(c) == 2, "expected two hits, got " + hits(c));
            aim(c, 0, 0, "between", 0);
            checkBadge(c, aim(c, -14, 0, "06-on", CYAN), 1);
            slowRotation(c);
            aim(c, 14, 0, "other", PURPLE);
            aim(c, 0, 0, "look-away", 0);
            server.runCommand("setblock 4 151 16 deepslate_diamond_ore");
            sync.run();
            aim(c, -14, 0, "aligned-near", CYAN);
            server.runCommand("setblock 2 151 8 air");
            sync.run();
            aim(c, -14, 0, "aligned-far", PURPLE);
            server.runCommand("setblock 4 151 16 air");
            server.runCommand("fill 1 151 8 5 151 8 diamond_ore");
            sync.run();
            aim(c, -22, 0, "walk-aim", CYAN);
            strafe(c);
            server.runCommand("fill 1 151 8 5 151 8 air");
            server.runCommand("setblock 2 151 8 diamond_ore");
            server.runCommand("tp @a 0.5 150 0.5 0 0");
            sync.run();
            input.lookAt(0, 0);
            c.waitTicks(12);
            counts(c, 1, 1);
            server.runCommand("fill 1 151 8 3 151 8 diamond_ore");
            server.runCommand("setblock 3 152 8 diamond_ore");
            server.runCommand("setblock 3 151 9 diamond_ore");
            server.runCommand("fill -3 151 8 -2 152 8 deepslate_diamond_ore");
            sync.run();
            c.waitTicks(6);
            counts(c, 4, 5);
            c.runOnClient(mc -> config.glow(100));
            aim(c, -9, -6, "hole", 0);
            Path five = aim(c, -14, 0, "veins", CYAN);
            checkWall(five);
            checkBadge(c, five, 5);
            server.runCommand("setblock 2 151 8 air");
            sync.run();
            c.waitTicks(6);
            counts(c, 1, 3, 4);
            aim(c, -14, 0, "broken-link", 0);
            aim(c, -20, 0, "split", CYAN);
            server.runCommand("setblock 2 151 8 diamond_ore");
            sync.run();
            c.waitTicks(6);
            counts(c, 4, 5);
            aim(c, 15, -3, "veins-angled", PURPLE);
            c.runOnClient(mc -> config.glow(0));
            checkWall(aim(c, -14, 0, "veins-sharp", CYAN));
            c.runOnClient(mc -> config.glow(70));
            server.runCommand("fill 1 151 8 3 152 9 diamond_ore");
            sync.run();
            c.waitTicks(6);
            counts(c, 4, 12);
            checkBadge(c, c.takeScreenshot("dozen"), 12);
            server.runCommand("fill 1 151 8 3 152 9 air");
            server.runCommand("fill -3 151 8 -2 152 8 air");
            server.runCommand("setblock 2 151 8 diamond_ore");
            server.runCommand("setblock -2 151 8 deepslate_diamond_ore");
            sync.run();
            c.waitTicks(6);
            counts(c, 1, 1);
            input.pressKey(toggle);
            c.waitTicks(2);
            check(hits(c) == 0, "toggle did not clear cache");
            counts(c);
            c.takeScreenshot("07-off");
            server.runCommand("setblock 2 151 8 air");
            sync.run();
            input.pressKey(toggle);
            c.waitTicks(12);
            check(hits(c) == 1, "stale entry after a change with Rayx off");
            server.runCommand("setblock 2 151 8 diamond_ore");
            sync.run();
            c.waitTicks(6);
            check(hits(c) == 2, "first replacement not detected");
            server.runCommand("setblock 2 151 8 air");
            sync.run();
            c.waitTicks(6);
            check(hits(c) == 1, "ghost after block removal");
            c.takeScreenshot("08-broken");
            server.runCommand("setblock 2 151 8 diamond_ore");
            sync.run();
            c.waitTicks(6);
            check(hits(c) == 2, "replacement not detected");
            server.runCommand("tp @a 0.5 150 -120.5 0 0");
            c.waitFor(mc -> mc.player.getZ() < -100);
            c.waitTicks(8);
            check(hits(c) == 0, "stale positions after travel");
            server.runCommand("tp @a 0.5 150 0.5 0 0");
            c.waitFor(mc -> mc.player.getZ() > 0);
            link.waitForChunksRender();
            c.waitTicks(16);
            check(hits(c) == 2, "lost positions on return");
            c.takeScreenshot("09-return");
            server.runCommand("execute in minecraft:the_nether run tp @a 0.5 150 0.5 0 0");
            c.waitFor(mc -> mc.level != null && mc.level.dimension().equals(Level.NETHER), 500);
            c.waitTicks(15);
            check(hits(c) == 0, "ghost in Nether");
            counts(c);
            c.takeScreenshot("10-nether");
            server.runCommand("execute in minecraft:overworld run tp @a 0.5 150 0.5 0 0");
            c.waitFor(mc -> mc.level != null && mc.level.dimension().equals(Level.OVERWORLD), 500);
            link.waitForChunksRender();
            c.waitTicks(16);
            check(hits(c) == 2, "lost positions after dimension change");
            counts(c, 1, 1);
            input.pressKey(menu);
            c.waitForScreen(RayxScreen.class);
            c.clickScreenButton("rayx.disable");
            click(c, tr("color", "#B388FF").getString(), 0);
            c.takeScreenshot("11-picker");
            text(c, "#oops");
            c.takeScreenshot("12-invalid");
            input.pressKey(InputConstants.KEY_ESCAPE);
            c.waitForScreen(RayxScreen.class);
            check(config.blocks().get(DEEP).color() == 0xB388FF, "cancel changed color");
            click(c, tr("color", "#B388FF").getString(), 0);
            text(c, "#ff598b");
            c.clickScreenButton("rayx.apply");
            input.pressKey(InputConstants.KEY_ESCAPE);
            c.waitTicks(12);
            check(hits(c) == 1, "disabled ore still detected");
            counts(c, 1);
            c.takeScreenshot("13-pink");
            input.pressKey(menu);
            click(c, tr("remove").getString(), 1);
            c.clickScreenButton("rayx.enable");
            input.pressKey(InputConstants.KEY_ESCAPE);
            c.waitTicks(12);
            check(hits(c) == 1 && config.blocks().get(ORE).color() == 0x00E5FF && !config.blocks().containsKey(DEEP), "wrong remaining ore");
            c.takeScreenshot("14-cyan");
            server.runCommand("setblock 2 151 8 oak_stairs[facing=west]");
            server.runCommand("setblock 0 151 8 chest");
            server.runCommand("setblock -2 151 8 oak_slab");
            c.runOnClient(mc -> {
                config = new Preferences();
                config.add("minecraft:oak_stairs");
                config.add("minecraft:chest");
                config.add("minecraft:oak_slab");
                config.glow(0);
                refresh();
            });
            c.waitTicks(16);
            check(hits(c) == 3, "missing shape");
            aim(c, 0, 0, "15-shapes", PURPLE);
            aim(c, 14, 0, "above-slab", 0);
            aim(c, 14, 2.5f, "slab", PINK);
            input.lookAt(0, 0);
            input.pressKey(toggle);
            server.runCommand("fill -14 136 7 14 164 30 stone");
            sync.run();
            link.waitForChunksRender();
            c.runOnClient(mc -> {
                config = new Preferences();
                config.add("minecraft:stone");
                refresh();
            });
            String off = timing(c);
            input.pressKey(toggle);
            String on = timing(c);
            LOG.info("RAYX TEST off={} on={} cached stone={}", off, on, hits(c));
            check(hits(c) > 18000, "stone test incomplete");
            c.runOnClient(mc -> {
                config = new Preferences();
                config.add(ORE);
                refresh();
                save();
                toggle.setKey(KEYBOARD.getOrCreate(InputConstants.KEY_K));
                menu.setKey(KEYBOARD.getOrCreate(InputConstants.KEY_J));
                KeyMapping.resetMapping();
                mc.options.save();
            });
            input.pressKey(InputConstants.KEY_K);
            check(!enabled, "rebound toggle");
            input.pressKey(InputConstants.KEY_J);
            c.waitForScreen(RayxScreen.class);
            c.clickScreenButton("rayx.add");
            input.typeChars("xg");
            input.pressKey(InputConstants.KEY_K);
            input.pressKey(InputConstants.KEY_J);
            check(!enabled, "rebound toggle activated in search");
            c.takeScreenshot("16-rebound");
            input.pressKey(InputConstants.KEY_ESCAPE);
            server.runCommand("fill -6 150 4 6 155 7 air");
            server.runCommand("setblock 2 151 8 diamond_ore");
            server.runCommand("setblock -2 151 8 diamond_ore");
            sync.run();
            input.lookAt(12f, 4f);
            input.pressKey(InputConstants.KEY_K);
            check(enabled, "rebound toggle could not enable");
            c.waitTicks(18);
            c.takeScreenshot("17-angled");
            input.pressKey(InputConstants.KEY_J);
            c.clickScreenButton("rayx.add");
            input.scroll(-5);
            input.resizeWindow(640, 480);
            c.waitTicks(3);
            c.takeScreenshot("18-compact");
            input.pressKey(InputConstants.KEY_ESCAPE);
        }
        check(!enabled, "still on after disconnect");
    }
}
