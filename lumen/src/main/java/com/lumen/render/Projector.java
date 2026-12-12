package com.lumen.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Projects world positions onto the GUI so we don't depend on the 3D render pipeline internals. */
public final class Projector {
    private static double ex, ey, ez, fx, fy, fz, rx, ry, rz, ux, uy, uz, f, aspect;
    private static int sw, sh;

    public static Vec3 eye() { return new Vec3(ex, ey, ez); }

    public static void begin(Minecraft mc, float pt, int w, int h) {
        LocalPlayer p = mc.player;
        Vec3 e = p.getEyePosition(pt);
        ex = e.x; ey = e.y; ez = e.z;
        double yaw = Math.toRadians(p.getViewYRot(pt)), pit = Math.toRadians(p.getViewXRot(pt));
        fx = -Math.sin(yaw) * Math.cos(pit); fy = -Math.sin(pit); fz = Math.cos(yaw) * Math.cos(pit);
        rx = -Math.cos(yaw); ry = 0; rz = -Math.sin(yaw);
        ux = ry * fz - rz * fy; uy = rz * fx - rx * fz; uz = rx * fy - ry * fx;
        double fov = Math.toRadians(mc.options.fov().get());
        f = 1.0 / Math.tan(fov / 2);
        aspect = (double) w / h; sw = w; sh = h;
    }

    /** Returns {x, y} in GUI coords, or null if behind the camera. */
    public static float[] project(double x, double y, double z) {
        double dx = x - ex, dy = y - ey, dz = z - ez;
        double zc = dx * fx + dy * fy + dz * fz;
        if (zc < 0.05) return null;
        double xc = dx * rx + dy * ry + dz * rz, yc = dx * ux + dy * uy + dz * uz;
        double nx = (xc / zc) * f / aspect, ny = (yc / zc) * f;
        return new float[]{(float) ((nx * 0.5 + 0.5) * sw), (float) ((0.5 - ny * 0.5) * sh)};
    }

    /** Screen-space bounding rect {minX, minY, maxX, maxY}, or null if any corner is behind the camera. */
    public static float[] bounds(AABB b) {
        double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (double x : xs) for (double y : ys) for (double z : zs) {
            float[] s = project(x, y, z);
            if (s == null) return null;
            minX = Math.min(minX, s[0]); maxX = Math.max(maxX, s[0]);
            minY = Math.min(minY, s[1]); maxY = Math.max(maxY, s[1]);
        }
        return new float[]{minX, minY, maxX, maxY};
    }
    private Projector() {}
}
