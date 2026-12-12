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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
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

    private static final int[][] PALETTES = {
        {0x3A1C9C, 0x9B3FE0, 0x3FA9F5}, {0x14C9A0, 0x8CFFDA, 0x7C4DFF}, {0x8FB8FF, 0xFFFFFF, 0xBFD8FF},
        {0xFF5F6D, 0xFFC371, 0x9B4DCA}, {0xFF3D00, 0xFF9100, 0xFFD740}};
    private record Tile(int x, double y, int z, long start) {}
    private record Spark(Vec3 pos, Vec3 vel, long start) {}
    private static final List<Tile> tiles = new ArrayList<>();
    private static final List<Spark> sparks = new ArrayList<>();

    /** Smoothly blends around the three palette colors; k can be any number. */
    public static int palette(Modules.Module o, float k) {
        int[] p = PALETTES[Math.round(o.get("Palette"))];
        float s = Mth.positiveModulo(k, 1f) * 3;
        int i = (int) s % 3, c1 = p[i], c2 = p[(i + 1) % 3];
        float f = s - (int) s;
        int r = (int) Mth.lerp(f, c1 >> 16 & 255, c2 >> 16 & 255), g = (int) Mth.lerp(f, c1 >> 8 & 255, c2 >> 8 & 255);
        return (r << 16) | (g << 8) | (int) Mth.lerp(f, c1 & 255, c2 & 255);
    }
    public static Entity target() {
        Entity e = Minecraft.getInstance().crosshairPickEntity;
        return Modules.TARGET.on && e instanceof LivingEntity && e.isAlive() && !e.isInvisible() ? e : null;
    }
    public static void hit(Entity e) {
        if (!Modules.HITS.on) return;
        for (int i = 0; i < (int) Modules.HITS.get("Amount"); i++) {
            Vec3 v = new Vec3(Math.random() - .5, Math.random() - .3, Math.random() - .5).scale(3);
            sparks.add(new Spark(e.position().add(0, e.getBbHeight() * .6, 0), v, System.currentTimeMillis()));
        }
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) { circles.clear(); trail.clear(); tiles.clear(); sparks.clear(); return; }
        long now = System.currentTimeMillis();
        if (Modules.TILES.on && p.onGround()) {
            int x = Mth.floor(p.getX()), z = Mth.floor(p.getZ());
            Tile last = tiles.isEmpty() ? null : tiles.get(tiles.size() - 1);
            if (last == null || last.x != x || last.z != z) tiles.add(new Tile(x, p.getY() + .015, z, now));
        }
        tiles.removeIf(c -> now - c.start > Modules.TILES.get("Duration") * 1000);
        sparks.removeIf(c -> now - c.start > 600);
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
        extras(ps, mc, cam, pt, t, pos, third);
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

        int style = Math.round(o.get("Style"));
        ps.pushPose();
        ps.translate(gx - cam.x, gy - cam.y, gz - cam.z);
        if (style >= 2) {
            fancy(ps.last().pose(), mc, shape, hit, style, t, r, g, b, alpha, Math.max(fill, .12f), w);
            ps.popPose();
            return;
        }
        Matrix4f m = ps.last().pose();
        if (fill > 0) shape.forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                box(m, x1 - e, y1 - e, z1 - e, x2 + e, y2 + e, z2 + e, r, g, b, fill));
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            if (style == 1) {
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

    private static void fancy(Matrix4f m, Minecraft mc, VoxelShape shape, BlockHitResult hit, int style, float t,
                              float r, float g, float b, float alpha, float fill, double w) {
        Modules.Module o = Modules.BLOCK;
        AABB bb = shape.bounds().inflate(.003);
        if (style == 2) {                       // Galaxy: nebula faces, colored edges, stars
            nebula(m, bb, o, t, fill * 2.2f);
            colorEdges(m, shape, o, t, alpha, w);
            stars(m, mc, bb.inflate(.01), o, 24, t);
        } else if (style == 3) {                // Gradient flowing up the block
            nebula(m, bb, o, t * 2, fill);
            colorEdges(m, shape, o, t * 2, alpha, w);
        } else if (style == 4) {                // Scan band
            double y = bb.minY + (bb.maxY - bb.minY) * (.5 + .5 * Math.sin(t * 2.5));
            box(m, bb.minX - .01, y - .025, bb.minZ - .01, bb.maxX + .01, y + .025, bb.maxZ + .01, r, g, b, alpha * .6f);
            shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> edge(m, x1, y1, z1, x2, y2, z2, w * .5, 0, r, g, b, alpha));
        } else if (style == 5) {                // Only the face you are looking at
            var d = hit.getDirection();
            double[] lo = {bb.minX, bb.minY, bb.minZ}, hi = {bb.maxX, bb.maxY, bb.maxZ};
            int axis = d.getStepX() != 0 ? 0 : d.getStepY() != 0 ? 1 : 2;
            double v = d.getStepX() + d.getStepY() + d.getStepZ() > 0 ? hi[axis] : lo[axis];
            lo[axis] = v - .004; hi[axis] = v + .004;
            box(m, lo[0], lo[1], lo[2], hi[0], hi[1], hi[2], r, g, b, Math.max(fill, .25f));
        } else if (style == 6) {                // Breathe
            AABB x = bb.inflate(.04 + .035 * Math.sin(t * 3));
            box(m, x.minX, x.minY, x.minZ, x.maxX, x.maxY, x.maxZ, r, g, b, fill);
            shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> edge(m, x1, y1, z1, x2, y2, z2, w, .2f, r, g, b, alpha));
        } else {                                // Sparkle
            shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> edge(m, x1, y1, z1, x2, y2, z2, w, 0, r, g, b, alpha));
            stars(m, mc, bb.inflate(.08), o, 40, t);
        }
    }
    private static void colorEdges(Matrix4f m, VoxelShape shape, Modules.Module o, float t, float alpha, double w) {
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            int c = palette(o, (float) (x1 + y2 + z1) * .25f + t * .2f);
            edge(m, x1, y1, z1, x2, y2, z2, w, .3f, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, alpha);
        });
    }
    private static void nebula(Matrix4f m, AABB b, Modules.Module o, float t, float alpha) {
        int n = 5;
        for (int face = 0; face < 6; face++)
            for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++) {
                    int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                    for (int[] c : corners) {
                        Vec3 v = onFace(b, face, c[0] / (double) n, c[1] / (double) n);
                        float k = (float) (Math.sin(v.x * 2.3 + t * .6) + Math.sin(v.y * 3.1 - t * .4) + Math.sin(v.z * 2.7 + t * .5));
                        int rgb = palette(o, k * .2f + t * .05f);
                        vert(m, v.x, v.y, v.z, (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f,
                                Math.min(1, alpha * (.75f + .25f * Mth.sin(k * 3))));
                    }
                }
    }
    private static Vec3 onFace(AABB b, int face, double u, double v) {
        double x = Mth.lerp(u, b.minX, b.maxX), y = Mth.lerp(v, b.minY, b.maxY), z = Mth.lerp(u, b.minZ, b.maxZ);
        return switch (face) {
            case 0 -> new Vec3(x, y, b.minZ);
            case 1 -> new Vec3(x, y, b.maxZ);
            case 2 -> new Vec3(b.minX, y, z);
            case 3 -> new Vec3(b.maxX, y, z);
            case 4 -> new Vec3(x, b.minY, Mth.lerp(v, b.minZ, b.maxZ));
            default -> new Vec3(x, b.maxY, Mth.lerp(v, b.minZ, b.maxZ));
        };
    }
    private static void stars(Matrix4f m, Minecraft mc, AABB b, Modules.Module o, int count, float t) {
        for (int i = 0; i < count; i++) {
            Vec3 v = onFace(b, i % 6, Mth.positiveModulo(i * .618f, 1f), Mth.positiveModulo(i * .377f + t * .03f, 1f));
            float tw = Math.max(0, Mth.sin(t * 3 + i * 1.7f));
            dot(m, mc, v.x, v.y, v.z, .008f + .018f * tw, palette(o, i * .13f), .3f + .7f * tw);
        }
    }
    /** Four-point sparkle that always faces the camera, with a white core. */
    private static void dot(Matrix4f m, Minecraft mc, double x, double y, double z, float s, int rgb, float a) {
        Vector3f rt = new Vector3f(s, 0, 0).rotate(mc.gameRenderer.getMainCamera().rotation());
        Vector3f up = new Vector3f(0, s, 0).rotate(mc.gameRenderer.getMainCamera().rotation());
        for (int layer = 0; layer < 2; layer++) {
            float k = layer == 0 ? 1.8f : .7f, al = layer == 0 ? a * .45f : a;
            float r = layer == 0 ? (rgb >> 16 & 255) / 255f : 1, g = layer == 0 ? (rgb >> 8 & 255) / 255f : 1, b = layer == 0 ? (rgb & 255) / 255f : 1;
            vert(m, x - rt.x * k, y - rt.y * k, z - rt.z * k, r, g, b, al);
            vert(m, x - up.x * k, y - up.y * k, z - up.z * k, r, g, b, al);
            vert(m, x + rt.x * k, y + rt.y * k, z + rt.z * k, r, g, b, al);
            vert(m, x + up.x * k, y + up.y * k, z + up.z * k, r, g, b, al);
        }
    }
    private static void colorRing(Matrix4f m, Modules.Module o, float radius, float width, float t, float alpha) {
        for (int i = 0; i < 64; i++) {
            float u = Mth.TWO_PI * i / 64, v = Mth.TWO_PI * (i + 1) / 64;
            int c = palette(o, i / 64f + t * .15f);
            float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
            vert(m, Mth.cos(u) * radius, 0, Mth.sin(u) * radius, r, g, b, alpha);
            vert(m, Mth.cos(v) * radius, 0, Mth.sin(v) * radius, r, g, b, alpha);
            vert(m, Mth.cos(v) * (radius + width), 0, Mth.sin(v) * (radius + width), r, g, b, 0);
            vert(m, Mth.cos(u) * (radius + width), 0, Mth.sin(u) * (radius + width), r, g, b, 0);
        }
    }

    private static void extras(PoseStack ps, Minecraft mc, Vec3 cam, float pt, float t, Vec3 pos, boolean third) {
        long now = System.currentTimeMillis();
        Entity e = target();
        if (e != null) {
            Modules.Module o = Modules.TARGET;
            Vec3 at = e.getPosition(pt);
            ps.pushPose();
            ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            Matrix4f m = ps.last().pose();
            double hw = e.getBbWidth() / 2 + .12, h = e.getBbHeight() + .1;
            AABB b = new AABB(-hw, 0, -hw, hw, h, hw);
            if (o.is("Nebula shell")) nebula(m, b, o, t * 1.5f, o.get("Opacity") * .55f);
            stars(m, mc, b.inflate(.08), o, (int) o.get("Stars"), t);
            for (int i = 0; i < 5; i++) {
                double ang = t * 2 + i * Math.PI * 2 / 5;
                dot(m, mc, Math.cos(ang) * (hw + .3), h * .5 + Math.sin(t * 1.5 + i) * h * .35,
                        Math.sin(ang) * (hw + .3), .04f, palette(o, i * .2f), .9f);
            }
            if (o.is("Ground ring")) colorRing(m, o, (float) hw + .2f, .2f, t, .85f);
            ps.popPose();
        }
        if (third && Modules.AURA.on) {
            Modules.Module o = Modules.AURA;
            float rad = o.get("Radius"), a = o.get("Opacity");
            ps.pushPose();
            ps.translate(pos.x - cam.x, pos.y - cam.y + .03, pos.z - cam.z);
            Matrix4f m = ps.last().pose();
            colorRing(m, o, rad, .09f, t, a);
            colorRing(m, o, rad * .72f, .04f, -t, a * .8f);
            for (int i = 0; i < 16; i++) {          // rune marks
                double ang = t * .6 + i * Math.PI / 8, q = rad * .86;
                double s = i % 2 == 0 ? .05 : .03;
                int c = palette(o, i / 16f + t * .1f);
                box(m, Math.cos(ang) * q - s, 0, Math.sin(ang) * q - s, Math.cos(ang) * q + s, .002, Math.sin(ang) * q + s,
                        (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, a);
            }
            int orbs = (int) o.get("Orbs");
            for (int i = 0; i < orbs; i++)
                for (int tail = 0; tail < 6; tail++) {
                    double ang = t * 1.8 + i * Math.PI * 2 / orbs - tail * .12;
                    dot(m, mc, Math.cos(ang) * rad, .9 + Math.sin(ang * 2) * .35, Math.sin(ang) * rad,
                            .05f - tail * .006f, palette(o, i / (float) orbs), a * (1 - tail / 7f));
                }
            ps.popPose();
        }
        if (third && Modules.HAT.on) {
            Modules.Module o = Modules.HAT;
            float w = o.get("Width"), a = o.get("Opacity");
            ps.pushPose();
            ps.translate(pos.x - cam.x, pos.y - cam.y + mc.player.getEyeHeight() + .22, pos.z - cam.z);
            Matrix4f m = ps.last().pose();
            for (int i = 0; i < 48; i++) {
                float u = Mth.TWO_PI * i / 48, v = Mth.TWO_PI * (i + 1) / 48;
                int c = palette(o, i / 48f + t * .15f);
                float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
                vert(m, 0, .3, 0, r, g, b, a); vert(m, 0, .3, 0, r, g, b, a);
                vert(m, Mth.cos(v) * w, 0, Mth.sin(v) * w, r, g, b, a * .7f);
                vert(m, Mth.cos(u) * w, 0, Mth.sin(u) * w, r, g, b, a * .7f);
            }
            colorRing(m, o, w - .015f, .025f, t, 1);
            ps.popPose();
        }
        for (Tile c : tiles) {
            Modules.Module o = Modules.TILES;
            float f = Math.min(1, (now - c.start) / (o.get("Duration") * 1000));
            int rgb = palette(o, (c.x + c.z) * .12f);
            ps.pushPose();
            ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
            box(ps.last().pose(), .06, 0, .06, .94, .002, .94, (rgb >> 16 & 255) / 255f,
                    (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, o.get("Opacity") * (1 - f));
            ps.popPose();
        }
        for (Spark s : sparks) {
            float age = (now - s.start) / 1000f, f = Math.min(1, age / .6f);
            Vec3 v = s.pos.add(s.vel.scale(age * (1 - f * .5))).add(0, -2.5 * age * age, 0).subtract(cam);
            dot(ps.last().pose(), mc, v.x, v.y, v.z, .035f * (1 - f), palette(Modules.HITS, (float) (f + s.vel.x)), 1 - f);
        }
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
