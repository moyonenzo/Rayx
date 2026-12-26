package nzlz;

import com.mojang.blaze3d.vertex.PoseStack;
import nzlz.Veins.Group;
import nzlz.mixin.GameRendererAccessor;
import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import static nzlz.RayxClient.*;

final class VeinLabels {
    private static final Map<Block, ItemStack> ICONS = new IdentityHashMap<>();
    private static final int HEIGHT = 16, GAP = 5;
    private static final int ICON_SIZE = 12, TEXT_X = 2 + ICON_SIZE + 2;

    static void register() {
        //? if >=26.4 {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, id("veins"), VeinLabels::extract);
        //? } else {
        /*HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, id("veins"), (g, delta) -> extract(g));
        *///? }
    }

    private static void extract(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        if (!enabled || client.level == null || client.player == null || screen(client) instanceof RayxScreen
                || INDEX.groups(client.level).isEmpty()) return;
        //? if >=26.2 {
        var state = client.gameRenderer.gameRenderState();
        //? } else {
        /*var state = client.gameRenderer.getGameRenderState();
        *///? }
        CameraRenderState camera = state.levelRenderState.cameraRenderState;
        PoseStack bob = new PoseStack();
        var effects = (GameRendererAccessor)client.gameRenderer;
        effects.rayx$bobHurt(camera, bob);
        if (state.optionsRenderState.bobView) effects.rayx$bobView(camera, bob);
        // The middle of the screen looks along -Z in view space. Undo the
        // interpolated rotation and walking animation for this very frame.
        Matrix4f view = new Matrix4f(bob.last().pose()).mul(camera.viewRotationMatrix);
        Matrix4f inverse = view.invert(new Matrix4f());
        Vec3 eye = camera.pos.add(new Vec3(inverse.getTranslation(new Vector3f())));
        Vec3 direction = new Vec3(inverse.transformDirection(new Vector3f(0, 0, -1)).normalize());
        var target = INDEX.targeted(client.level, eye, direction);
        if (target == null) return;
        var label = project(state.windowRenderState, target, camera, new Matrix4f(camera.projectionMatrix).mul(view));
        if (label == null) return;
        // Move the entire badge at subpixel precision without delaying aim changes.
        g.pose().pushMatrix().translate(label.x(), label.y());
        try {
            draw(g, target, label.width());
        } finally {
            g.pose().popMatrix();
        }
    }

    private static LabelLayout project(WindowRenderState window, Group<Block> group,
                                       CameraRenderState camera, Matrix4f matrix) {
        var vertex = new Vector4f();
        // Project the whole bounding box to keep a gap above its highest visible corner.
        float left = Float.POSITIVE_INFINITY, right = Float.NEGATIVE_INFINITY;
        float top = Float.NEGATIVE_INFINITY, bottom = Float.POSITIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? group.minX() : group.maxX() + 1;
            double y = (i & 2) == 0 ? group.minY() : group.maxY() + 1;
            double z = (i & 4) == 0 ? group.minZ() : group.maxZ() + 1;
            matrix.transform(vertex.set((float)(x-camera.pos.x), (float)(y-camera.pos.y), (float)(z-camera.pos.z), 1));
            if (vertex.w < .05f) continue;
            float sx = vertex.x / vertex.w, sy = vertex.y / vertex.w;
            left = Math.min(left, sx);
            right = Math.max(right, sx);
            bottom = Math.min(bottom, sy);
            top = Math.max(top, sy);
        }
        if (left > 1 || right < -1 || bottom > 1 || top < -1) return null;
        int width = TEXT_X + Minecraft.getInstance().font.width(countText(group.count())) + 3;
        return LabelLayout.above(left, right, top, (float)window.width / window.guiScale,
            (float)window.height / window.guiScale, width, HEIGHT + GAP);
    }

    static String countText(int count) {
        return "x" + count;
    }

    private static void draw(GuiGraphicsExtractor g, Group<Block> group, int width) {
        int color = 0xFF000000 | INDEX.color(group.type());
        g.fill(0, 0, width, HEIGHT, 0xE509111D);
        g.fill(0, HEIGHT - 1, width, HEIGHT, color);
        int mid = width/2;
        g.fill(mid - 2, HEIGHT, mid + 3, HEIGHT + 1, color);
        g.fill(mid - 1, HEIGHT + 1, mid + 2, HEIGHT + 2, color);
        ItemStack icon = ICONS.computeIfAbsent(group.type(), type -> {
            ItemStack stack = type.asItem().getDefaultInstance();
            return stack.isEmpty() ? Items.BARRIER.getDefaultInstance() : stack;
        });
        // Only scale the inventory icon. Keep the counter at the native font size.
        g.pose().pushMatrix().translate(2, (HEIGHT - ICON_SIZE) / 2f).scale(ICON_SIZE / 16f);
        try {
            g.item(icon, 0, 0);
        } finally {
            g.pose().popMatrix();
        }
        g.text(Minecraft.getInstance().font, countText(group.count()), TEXT_X, 4, 0xFFFFFFFF, true);
    }
}
