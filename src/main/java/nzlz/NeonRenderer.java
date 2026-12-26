package nzlz;

//? if >=26.4 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
//? }
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
//? if >=26.3 {
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.*;
//? } else {
/*import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.CompareOp;
*///? }
//? if >=26.2 && <26.3 {
/*import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
*///? }
//? if <26.2 {
/*import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
*///? }
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.*;
import net.minecraft.client.Minecraft;
//? if >=26.4 {
import net.minecraft.client.renderer.RenderPassLayouts;
//? }
//? if >=26.2 {
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.StagedVertexBuffer;
//? }
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import static nzlz.RayxClient.*;

final class NeonRenderer {
    private static final RenderPipeline NEON = RenderPipeline.builder()
        .withLocation(id("pipeline/neon"))
        .withVertexShader(id("core/neon")).withFragmentShader(id("core/neon"))
        //? if >=26.2 {
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        //? } else {
        /*.withUniform("Globals", UniformType.UNIFORM_BUFFER)
        .withUniform("Projection", UniformType.UNIFORM_BUFFER)
        .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
        .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
        *///? }
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN, true))
        .withCull(false).build();
    private static final RenderStateDataKey<Frame> FRAME = RenderStateDataKey.create(() -> "Rayx edges");
    //? if >=26.2 {
    private static final StagedVertexBuffer BUFFER = new StagedVertexBuffer(() -> "Rayx", 65536);
    //? }
    private static final Map<Block, GridEdges> GRIDS = new IdentityHashMap<>();
    private static TextureTarget layer;

    private record Edge(float x, float y, float z, int axis, float length, int color) {}
    private record Frame(long[] units, Edge[] shapes, Vec3 offset, float width, float glow) {}

    static void register() {
        //? if >=26.2 {
        LevelExtractionEvents.END_EXTRACTION.register(NeonRenderer::extract);
        //? } else {
        /*LevelRenderEvents.END_EXTRACTION.register(NeonRenderer::extract);
        *///? }
        //? if >=26.3 {
        LevelRenderEvents.AFTER_RENDER_PASS.register(NeonRenderer::drawEdges);
        //? } else {
        /*LevelRenderEvents.END_MAIN.register(NeonRenderer::drawEdges);
        *///? }
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            releaseLayer();
            //? if >=26.2 {
            BUFFER.close();
            //? }
        });
        VeinLabels.register();
    }

    private static void releaseLayer() {
        if (layer != null) {
            layer.destroyBuffers();
            layer = null;
        }
    }

    private static void extract(LevelExtractionContext context) {
        var state = context.levelState();
        state.setData(FRAME, null);
        var player = Minecraft.getInstance().player;
        if (!enabled || player == null || INDEX.active() == 0) {
            GRIDS.clear();
            return;
        }
        var camera = state.cameraRenderState;
        var center = player.position();
        var origin = player.blockPosition();
        int rangeSq = config.range() * config.range();
        Set<Edge> shapes = new LinkedHashSet<>();
        GRIDS.keySet().removeIf(type -> INDEX.color(type) < 0);
        var pos = new BlockPos.MutableBlockPos();
        for (var matches : INDEX.sections(context.level())) {
            if (matches.positions.isEmpty() || !camera.cullFrustum.isVisible(matches.bounds)) continue;
            for (int n = matches.positions.nextSetBit(0); n >= 0; n = matches.positions.nextSetBit(n + 1)) {
                int sx = n & 15, sy = n >>> 8, sz = (n >>> 4) & 15;
                int x = (int)matches.bounds.minX + sx;
                int y = (int)matches.bounds.minY + sy;
                int z = (int)matches.bounds.minZ + sz;
                if (center.distanceToSqr(x + .5, y + .5, z + .5) > rangeSq) continue;
                pos.set(x, y, z);
                if (!camera.cullFrustum.isVisible(new AABB(pos))) continue;
                var block = matches.section.getBlockState(sx, sy, sz);
                int color = INDEX.color(block.getBlock());
                if (color < 0) continue;
                var grid = GRIDS.computeIfAbsent(block.getBlock(), type -> new GridEdges());
                int dx = x - origin.getX(), dy = y - origin.getY(), dz = z - origin.getZ();
                var shape = block.getShape(context.level(), pos);
                if (shape == Shapes.block() || shape.isEmpty()) {
                    grid.cube(dx, dy, dz, color);
                } else {
                    shape.forAllEdges((a, b, c, d, e, f) -> {
                        int axis = a != d ? 0 : b != e ? 1 : 2;
                        float length = (float)(Math.abs(a-d) + Math.abs(b-e) + Math.abs(c-f));
                        float ox = dx + (float)Math.min(a,d), oy = dy + (float)Math.min(b,e), oz = dz + (float)Math.min(c,f);
                        if (length == 1 && ox == (int)ox && oy == (int)oy && oz == (int)oz) {
                            grid.add((int)ox, (int)oy, (int)oz, axis, color);
                        } else if (length > 0) {
                            shapes.add(new Edge(ox, oy, oz, axis, length, color));
                        }
                    });
                }
            }
        }
        LongArrayList lines = new LongArrayList();
        for (var grid : GRIDS.values()) {
            if (grid.isEmpty()) grid.release();
            else lines.addElements(lines.size(), grid.finish());
        }
        if (lines.isEmpty() && shapes.isEmpty()) return;
        Vec3 offset = Vec3.atLowerCornerOf(origin).subtract(camera.pos);
        state.setData(FRAME, new Frame(lines.toLongArray(), shapes.toArray(Edge[]::new), offset,
            (float)config.width(), config.glow() / 100f));
    }

    private static void writeEdges(Frame frame, VertexConsumer vertices) {
        for (long u : frame.units) {
            emit(vertices, frame.offset, GridEdges.x(u), GridEdges.y(u), GridEdges.z(u),
                GridEdges.axis(u), GridEdges.length(u), GridEdges.rgb(u));
        }
        for (Edge e : frame.shapes) emit(vertices, frame.offset, e.x, e.y, e.z, e.axis, e.length, e.color);
    }

    // Each quad carries its start and an axis/length pair. The vertex shader
    // expands this segment in screen pixels and clips it at the camera.
    private static void emit(VertexConsumer out, Vec3 offset, float x, float y, float z, int axis, float length, int rgb) {
        for (int i = 0; i < 4; i++) {
            out.addVertex(x + (float)offset.x, y + (float)offset.y, z + (float)offset.z)
                .setUv(axis, length).setColor(0xFF000000 | rgb);
        }
    }

    private static void drawEdges(LevelTerrainRenderContext context) {
        Frame frame = context.levelState().getData(FRAME);
        if (frame == null) {
            releaseLayer();
            return;
        }
        //? if >=26.2 {
        var target = context.gameRenderer().mainRenderTarget();
        //? } else {
        /*var target = Minecraft.getInstance().getMainRenderTarget();
        *///? }
        if (layer == null) {
            //? if >=26.3 {
            layer = new TextureTarget("Rayx coverage", target.width, target.height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
            //? } else if >=26.2 {
            /*layer = new TextureTarget("Rayx coverage", target.width, target.height, true, GpuFormat.RGBA8_UNORM);
            *///? } else {
            /*layer = new TextureTarget("Rayx coverage", target.width, target.height, true);
            *///? }
        } else if (layer.width != target.width || layer.height != target.height) {
            layer.resize(target.width, target.height);
        }

        // All versions use a private depth attachment for peak coverage.
        // No terrain depth test, no additive end caps, just one composite.
        //? if >=26.2 {
        var draw = BUFFER.appendDraw(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS);
        writeEdges(frame, BUFFER.getVertexBuilder(draw));
        BUFFER.upload();
        var info = BUFFER.getExecuteInfo(draw);
        var modelView = RenderSystem.getModelViewMatrixCopy();
        //? } else {
        /*var builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        writeEdges(frame, builder);
        var modelView = RenderSystem.getModelViewMatrix();
        *///? }
        var transform = RenderSystem.getDynamicUniforms().writeTransform(modelView,
            new Vector4f(frame.width, frame.glow, 0, 1), new Vector3f(), new Matrix4f());
        //? if >=26.2 {
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
            () -> "Rayx peak coverage",
        //? } else {
        /*try (var mesh = builder.buildOrThrow()) {
            var vertices = DefaultVertexFormat.POSITION_TEX_COLOR.uploadImmediateVertexBuffer(mesh.vertexBuffer());
            var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            int count = mesh.drawState().indexCount();
            var indexBuffer = indices.getBuffer(count);
            try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Rayx peak coverage",
        *///? }
            //? if >=26.4 {
            RenderPassLayouts.COLOR_DEPTH,
            //? }
            //? if >=26.2 {
            layer.getColorTextureView(), Optional.of(new Vector4f(0, 0, 0, 0)),
            //? } else {
            /*layer.getColorTextureView(), OptionalInt.of(0),
            *///? }
            layer.getDepthTextureView(), OptionalDouble.of(0))) {
            //? if >=26.4 {
            pass.setPipeline(RenderSystem.getCompiledPipeline(NEON, pass.activeSubpass()));
            //? } else if >=26.3 {
            /*pass.setPipeline(RenderSystem.getCompiledPipeline(NEON));
            *///? } else {
            /*pass.setPipeline(NEON);
            *///? }
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);
            //? if >=26.2 {
            pass.setVertexBuffer(0, info.vertexBuffer().slice());
            pass.setIndexBuffer(info.indexBuffer(), info.indexType());
            pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
        } finally {
            BUFFER.endFrame();
            //? } else {
            /*pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(0, 0, count, 1);
            }
            *///? }
        }
        //? if >=26.4 || <26.2 {
        layer.blitAndBlendToTexture(target.getColorTextureView());
        //? } else {
        /*layer.blitAndBlendToTexture(target.getColorTextureView(), layer.getDepthTextureView());
        *///? }
    }
}
