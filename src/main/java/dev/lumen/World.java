package dev.lumen;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class World {
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("lumen", "pipeline/glow"))
            .withCull(false)
            .withDepthWrite(false)
            .build());
    private static final ByteBufferBuilder ALLOC = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private static MappableRingBuffer ring;
    private static BufferBuilder buf;

    private record Circle(Vec3 pos, long start) {}
    private static final List<Circle> circles = new ArrayList<>();
    private static final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private static boolean wasGround = true;

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) { circles.clear(); trail.clear(); return; }
        if (Modules.JUMP.on && wasGround && !p.onGround() && p.getDeltaMovement().y > 0)
            circles.add(new Circle(new Vec3(p.xo, p.yo + .02, p.zo), System.currentTimeMillis()));
        wasGround = p.onGround();
        circles.removeIf(c -> System.currentTimeMillis() - c.start > Modules.JUMP.get("Duration") * 1000);
        trail.addFirst(p.position());
        while (trail.size() > 16) trail.removeLast();
    }

    public static void render(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        Vec3 cam = ctx.worldState().cameraRenderState.pos;
        PoseStack ps = ctx.matrices();
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float t = (System.currentTimeMillis() % 1_000_000L) / 1000f;
        buf = new BufferBuilder(ALLOC, PIPELINE.getVertexFormatMode(), PIPELINE.getVertexFormat());

        sky(ps.last().pose(), t, Math.max(192, mc.options.getEffectiveRenderDistance() * 16 * 1.8f));

        Vec3 pos = p.getPosition(pt);
        boolean third = !mc.options.getCameraType().isFirstPerson();
        float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);

        if (Modules.WINGS.on && third && !p.isInvisible()) {
            ps.pushPose();
            ps.translate(pos.x - cam.x, pos.y - cam.y + (p.isCrouching() ? 1.05 : 1.3), pos.z - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(-yaw));
            ps.translate(0, 0, -.2);
            float flap = 22 + 16 * Mth.sin(t * 3 * Modules.WINGS.get("Flap speed"));
            for (int side = -1; side <= 1; side += 2) wing(ps, side, flap);
            ps.popPose();
        }
        if (Modules.HALO.on && third) {
            ps.pushPose();
            ps.translate(pos.x - cam.x, pos.y - cam.y + p.getBbHeight() + .28, pos.z - cam.z);
            float r = Modules.HALO.get("Radius"), o = Modules.HALO.get("Opacity");
            ring(ps.last().pose(), r - .03f, r, o, o);
            ring(ps.last().pose(), r, r + .09f, o * .5f, 0);
            ps.popPose();
        }
        for (Circle c : circles) {
            float f = Math.min(1, (System.currentTimeMillis() - c.start) / (Modules.JUMP.get("Duration") * 1000));
            float r = .2f + (1 - (1 - f) * (1 - f) * (1 - f)) * Modules.JUMP.get("Radius");
            float o = Modules.JUMP.get("Opacity") * (1 - f);
            ps.pushPose();
            ps.translate(c.pos.x - cam.x, c.pos.y - cam.y, c.pos.z - cam.z);
            ring(ps.last().pose(), Math.max(0, r - .3f), r, 0, o);
            ring(ps.last().pose(), r, r + .05f, o, 0);
            ps.popPose();
        }
        if (Modules.TRAIL.on && third && trail.size() > 1) {
            Matrix4f m = ps.last().pose();
            Vec3 prev = null;
            int i = 0, n = trail.size();
            for (Vec3 v : trail) {
                if (i == 0) v = pos;
                if (prev != null) {
                    float a1 = Modules.TRAIL.get("Opacity") * (1 - (i - 1f) / n), a2 = Modules.TRAIL.get("Opacity") * (1 - (float) i / n);
                    Vec3 q = prev.subtract(cam), r = v.subtract(cam);
                    vert(m, q.x, q.y + .2, q.z, 1, 1, 1, a1); vert(m, r.x, r.y + .2, r.z, 1, 1, 1, a2);
                    vert(m, r.x, r.y + 1.1, r.z, 1, 1, 1, 0); vert(m, q.x, q.y + 1.1, q.z, 1, 1, 1, 0);
                }
                prev = v; i++;
            }
        }
        if (Modules.BLOCK.on) block(ps, mc, cam, t);
        if (Modules.MOTES.on) motes(ps.last().pose(), mc, cam, t);
        flush(mc);
    }

    private static double gx, gy, gz;
    private static long lastBlock;

    private static void block(PoseStack ps, Minecraft mc, Vec3 cam, float t) {
        if (mc.options.hideGui || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos bp = hit.getBlockPos();
        VoxelShape shape = mc.level.getBlockState(bp).getShape(mc.level, bp);
        if (shape.isEmpty()) return;
        Modules.Module o = Modules.BLOCK;
        long now = System.currentTimeMillis();
        double k = o.is("Smooth glide") && now - lastBlock < 200 ? 1 - Math.exp(-(now - lastBlock) * .02) : 1;
        lastBlock = now;
        gx += (bp.getX() - gx) * k; gy += (bp.getY() - gy) * k; gz += (bp.getZ() - gz) * k;

        int rgb = o.is("Rainbow") ? Mth.hsvToRgb((t * .15f) % 1, .6f, 1)
                : ((int) (o.get("Red") * 255) << 16) | ((int) (o.get("Green") * 255) << 8) | (int) (o.get("Blue") * 255);
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        float pulse = o.is("Pulse") ? .65f + .35f * Mth.sin(t * 4) : 1;
        float alpha = o.get("Opacity") * pulse, fill = o.get("Fill") * pulse, glow = o.get("Glow") * pulse;
        double w = o.get("Thickness") / 2, e = .002;

        ps.pushPose();
        ps.translate(gx - cam.x, gy - cam.y, gz - cam.z);
        Matrix4f m = ps.last().pose();
        if (fill > 0) shape.forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                box(m, x1 - e, y1 - e, z1 - e, x2 + e, y2 + e, z2 + e, r, g, b, fill));
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            if (o.is("Style")) {
                double f = .25;
                edge(m, x1, y1, z1, x1 + (x2 - x1) * f, y1 + (y2 - y1) * f, z1 + (z2 - z1) * f, w, glow, r, g, b, alpha);
                edge(m, x2 - (x2 - x1) * f, y2 - (y2 - y1) * f, z2 - (z2 - z1) * f, x2, y2, z2, w, glow, r, g, b, alpha);
            } else edge(m, x1, y1, z1, x2, y2, z2, w, glow, r, g, b, alpha);
        });
        ps.popPose();
    }
    private static void edge(Matrix4f m, double x1, double y1, double z1, double x2, double y2, double z2,
                             double w, float glow, float r, float g, float b, float a) {
        box(m, Math.min(x1, x2) - w, Math.min(y1, y2) - w, Math.min(z1, z2) - w,
               Math.max(x1, x2) + w, Math.max(y1, y2) + w, Math.max(z1, z2) + w, r, g, b, a);
        if (glow > 0) {
            double s = w * 3.5;
            box(m, Math.min(x1, x2) - s, Math.min(y1, y2) - s, Math.min(z1, z2) - s,
                   Math.max(x1, x2) + s, Math.max(y1, y2) + s, Math.max(z1, z2) + s, r, g, b, glow * .3f);
        }
    }
    private static void box(Matrix4f m, double a, double b, double c, double d, double e, double f,
                            float r, float g, float bl, float al) {
        double[][] q = {
            {a,b,c, d,b,c, d,e,c, a,e,c}, {a,b,f, d,b,f, d,e,f, a,e,f},
            {a,b,c, a,b,f, a,e,f, a,e,c}, {d,b,c, d,b,f, d,e,f, d,e,c},
            {a,b,c, d,b,c, d,b,f, a,b,f}, {a,e,c, d,e,c, d,e,f, a,e,f}};
        for (double[] s : q)
            for (int i = 0; i < 12; i += 3) vert(m, s[i], s[i + 1], s[i + 2], r, g, bl, al);
    }

    private static void sky(Matrix4f m, float t, float radius) {
        if (Modules.SKY.on || Modules.ATMOS.on) {
            int seg = 32;
            float[] el = {-8, 0, 8, 20, 45, 90};
            for (int e = 0; e < el.length - 1; e++)
                for (int i = 0; i < seg; i++) {
                    float a1 = Mth.TWO_PI * i / seg, a2 = Mth.TWO_PI * (i + 1) / seg;
                    dome(m, radius, a1, el[e]); dome(m, radius, a2, el[e]);
                    dome(m, radius, a2, el[e + 1]); dome(m, radius, a1, el[e + 1]);
                }
        }
        if (Modules.AURORA.on) {
            float o = Modules.AURORA.get("Opacity"), r = radius * .9f;
            for (int band = 0; band < 3; band++)
                for (int i = 0; i < 48; i++) {
                    float a1 = -2.4f + i * .1f, a2 = a1 + .1f;
                    float h1 = r * (.28f + band * .12f) + r * .06f * Mth.sin(a1 * 4 + t * .4f + band);
                    float h2 = r * (.28f + band * .12f) + r * .06f * Mth.sin(a2 * 4 + t * .4f + band);
                    float o1 = o * Mth.sin(Mth.PI * i / 48), o2 = o * Mth.sin(Mth.PI * (i + 1) / 48);
                    float x1 = Mth.cos(a1) * r * .8f, z1 = Mth.sin(a1) * r * .8f;
                    float x2 = Mth.cos(a2) * r * .8f, z2 = Mth.sin(a2) * r * .8f;
                    vert(m, x1, h1, z1, .8f, 1, .95f, o1); vert(m, x2, h2, z2, .8f, 1, .95f, o2);
                    vert(m, x2, h2 + r * .16f, z2, .8f, .9f, 1, 0); vert(m, x1, h1 + r * .16f, z1, .8f, .9f, 1, 0);
                }
        }
    }
    private static void dome(Matrix4f m, float radius, float az, float elDeg) {
        float el = elDeg * Mth.DEG_TO_RAD, h = radius * Mth.cos(el);
        float glow = Modules.ATMOS.on ? Modules.ATMOS.get("Horizon glow") * Math.max(0, 1 - Math.abs(elDeg) / 25f) : 0;
        float tint = Modules.SKY.on ? Modules.SKY.get("Opacity") : 0;
        float a = Math.min(1, tint + glow), w = a > 0 ? glow / a : 0;
        float r = Mth.lerp(w, Modules.SKY.get("Red"), 1), g = Mth.lerp(w, Modules.SKY.get("Green"), 1), b = Mth.lerp(w, Modules.SKY.get("Blue"), 1);
        vert(m, h * Mth.cos(az), radius * Mth.sin(el), h * Mth.sin(az), r, g, b, a);
    }

    private static void wing(PoseStack ps, int side, float flap) {
        float s = Modules.WINGS.get("Size"), o = Modules.WINGS.get("Opacity");
        ps.pushPose();
        ps.translate(side * .08, 0, 0);
        ps.mulPose(Axis.YP.rotationDegrees(side * flap));
        ps.scale(s, s, s);
        Matrix4f m = ps.last().pose();
        // three layers of feathers fanning out from the shoulder
        for (int layer = 0; layer < 3; layer++) {
            int count = 9 - layer;
            float len = 1.35f - layer * .35f, z = -layer * .012f;
            for (int i = 0; i < count; i++) {
                float f = i / (float) (count - 1);
                float ang = (58 - 118 * f) * Mth.DEG_TO_RAD;
                float l = len * (1 - .45f * f);
                float bx = side * (.05f + .35f * (1 - f) * (1 - layer * .2f)), by = .22f * (1 - f) - .05f;
                float dx = side * Mth.cos(ang), dy = Mth.sin(ang), wx = -side * dy * .085f, wy = Mth.cos(ang) * .085f;
                float mx = bx + dx * l * .65f, my = by + dy * l * .65f, tx = bx + dx * l, ty = by + dy * l;
                vert(m, bx, by, z, 1, 1, 1, o * .5f);
                vert(m, mx + wx, my + wy, z, 1, 1, 1, o);
                vert(m, tx, ty, z, 1, 1, 1, o * .15f);
                vert(m, mx - wx, my - wy, z, 1, 1, 1, o);
            }
        }
        ps.popPose();
    }

    private static void ring(Matrix4f m, float r1, float r2, float a1, float a2) {
        for (int i = 0; i < 64; i++) {
            float u = Mth.TWO_PI * i / 64, v = Mth.TWO_PI * (i + 1) / 64;
            vert(m, Mth.cos(u) * r1, 0, Mth.sin(u) * r1, 1, 1, 1, a1);
            vert(m, Mth.cos(v) * r1, 0, Mth.sin(v) * r1, 1, 1, 1, a1);
            vert(m, Mth.cos(v) * r2, 0, Mth.sin(v) * r2, 1, 1, 1, a2);
            vert(m, Mth.cos(u) * r2, 0, Mth.sin(u) * r2, 1, 1, 1, a2);
        }
    }

    private static void motes(Matrix4f m, Minecraft mc, Vec3 cam, float t) {
        Vector3f right = new Vector3f(.025f, 0, 0).rotate(mc.gameRenderer.getMainCamera().rotation());
        Vector3f up = new Vector3f(0, .025f, 0).rotate(mc.gameRenderer.getMainCamera().rotation());
        for (int i = 0; i < (int) Modules.MOTES.get("Amount"); i++) {
            // fixed world positions that wrap inside a 24-block box around you
            double x = wrap(i * 7.31 + Math.sin(t * .3 + i) - cam.x);
            double y = wrap(i * 3.77 - t * .15 - cam.y);
            double z = wrap(i * 11.93 + Math.cos(t * .25 + i) - cam.z);
            float a = Modules.MOTES.get("Opacity") * (.6f + .4f * Mth.sin(t * 2 + i));
            vert(m, x - right.x, y - right.y, z - right.z, 1, 1, 1, a);
            vert(m, x - up.x, y - up.y, z - up.z, 1, 1, 1, a);
            vert(m, x + right.x, y + right.y, z + right.z, 1, 1, 1, a);
            vert(m, x + up.x, y + up.y, z + up.z, 1, 1, 1, a);
        }
    }
    private static double wrap(double v) { return ((v % 24) + 24) % 24 - 12; }

    private static void vert(Matrix4f m, double x, double y, double z, float r, float g, float b, float a) {
        buf.addVertex(m, (float) x, (float) y, (float) z).setColor(r, g, b, a);
    }

    // Upload and draw, following the Fabric 1.21.11 world rendering docs
    private static void flush(Minecraft mc) {
        MeshData mesh = buf.build();
        if (mesh == null) return;
        MeshData.DrawState state = mesh.drawState();
        VertexFormat format = state.format();
        int size = state.vertexCount() * format.getVertexSize();
        if (ring == null || ring.size() < size) {
            if (ring != null) ring.close();
            ring = new MappableRingBuffer(() -> "lumen vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, size * 2);
        }
        try (GpuBuffer.MappedView view = RenderSystem.getDevice().createCommandEncoder()
                .mapBuffer(ring.currentBuffer().slice(0, mesh.vertexBuffer().remaining()), false, true)) {
            MemoryUtil.memCopy(mesh.vertexBuffer(), view.data());
        }
        mesh.sortQuads(ALLOC, RenderSystem.getProjectionType().vertexSorting());
        GpuBuffer indices = PIPELINE.getVertexFormat().uploadImmediateIndexBuffer(mesh.indexBuffer());
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "lumen",
                mc.getMainRenderTarget().getColorTextureView(), OptionalInt.empty(),
                mc.getMainRenderTarget().getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, ring.currentBuffer());
            pass.setIndexBuffer(indices, mesh.drawState().indexType());
            pass.drawIndexed(0, 0, state.indexCount(), 1);
        }
        mesh.close();
        ring.rotate();
    }
}
