package com.lumen.render;

import com.lumen.config.Config;
import com.lumen.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class Overlay {
    private static int frames, fps;
    private static long lastSec = System.nanoTime();

    public static void render(GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;

        long now = System.nanoTime();
        frames++;
        if (now - lastSec >= 1_000_000_000L) { fps = frames; frames = 0; lastSec = now; }

        int w = g.guiWidth(), h = g.guiHeight();
        Font font = mc.font;

        if (Modules.ATMOSPHERE.isEnabled()) atmosphere(g, w, h);

        Projector.begin(mc, pt, w, h);
        entities(g, mc, font, pt);
        if (Modules.BLOCK_OVERLAY.isEnabled()) blockOverlay(g, mc, font, w, h);
        if (Modules.TRAJECTORIES.isEnabled()) trajectories(g, mc, pt);
        if (Modules.WAYPOINTS.isEnabled()) waypoints(g, mc, font);

        if (Modules.WATERMARK.isEnabled()) {
            String t = "LUMEN";
            String s = "  |  " + fps + " FPS";
            int pw = font.width(t) + font.width(s) + 12;
            Draw.panel(g, 4, 4, pw, 16);
            g.drawString(font, t, 10, 8, 0xFF000000 | Draw.YELLOW);
            g.drawString(font, s, 10 + font.width(t), 8, 0xFFFFFFFF);
        }
        if (Modules.COORDS.isEnabled()) {
            LocalPlayer p = mc.player;
            String s = String.format("XYZ  %d  %d  %d   %s", (int) Math.floor(p.getX()), (int) Math.floor(p.getY()),
                    (int) Math.floor(p.getZ()), p.getDirection().getName());
            Draw.panel(g, 4, h - 40, font.width(s) + 12, 16);
            g.drawString(font, s, 10, h - 36, 0xFFFFFFFF);
        }
        if (Modules.RADAR.isEnabled()) radar(g, mc, w, pt);
    }

    private static void atmosphere(GuiGraphics g, int w, int h) {
        g.fill(0, 0, w, h, 0x14FFB800);
        int n = 36;
        for (int i = 0; i < n; i++) {
            int a = (int) (80 * Math.pow(1 - i / (double) n, 2));
            int c = a << 24;
            g.fill(0, i, w, i + 1, c);
            g.fill(0, h - i - 1, w, h - i, c);
            g.fill(i, 0, i + 1, h, c);
            g.fill(w - i - 1, 0, w - i, h, c);
        }
    }

    private static void entities(GuiGraphics g, Minecraft mc, Font font, float pt) {
        boolean pEsp = Modules.PLAYER_ESP.isEnabled(), iEsp = Modules.ITEM_ESP.isEnabled(), labels = Modules.LABELS.isEnabled();
        if (!pEsp && !iEsp && !labels) return;
        Vec3 eye = Projector.eye();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player) continue;
            boolean isPlayer = e instanceof Player, isItem = e instanceof ItemEntity;
            if (!isPlayer && !isItem) continue;
            boolean box = isPlayer ? pEsp : iEsp;
            if (!box && !labels) continue;

            Vec3 ip = e.getPosition(pt);
            double dist = ip.distanceTo(eye);
            if (dist > 128) continue;
            AABB bb = e.getBoundingBox().move(ip.subtract(e.position()));
            float[] r = Projector.bounds(bb);
            if (r == null) continue;
            int x1 = (int) r[0], y1 = (int) r[1], x2 = (int) r[2], y2 = (int) r[3];
            int rgb = isPlayer ? Draw.YELLOW : Draw.WHITE;

            if (box) {
                Draw.outline(g, x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xAA000000);
                Draw.outline(g, x1, y1, x2, y2, 0xFF000000 | rgb);
                if (e instanceof LivingEntity le) {
                    float frac = Math.max(0, Math.min(1, le.getHealth() / Math.max(1f, le.getMaxHealth())));
                    int bx = x1 - 5, bh = y2 - y1;
                    g.fill(bx - 1, y1 - 1, bx + 3, y2 + 1, 0xAA000000);
                    g.fill(bx, y2 - (int) (bh * frac), bx + 2, y2, 0xFF000000 | Draw.YELLOW);
                }
            }
            if (labels) {
                String s;
                if (e instanceof ItemEntity ie) {
                    s = ie.getItem().getCount() + "x " + ie.getItem().getHoverName().getString();
                } else {
                    LivingEntity le = (LivingEntity) e;
                    s = e.getName().getString() + "  " + (int) le.getHealth() + "hp  " + (int) dist + "m";
                }
                Draw.label(g, font, s, (x1 + x2) / 2, y1 - 14, rgb);
            }
        }
    }

    private static void blockOverlay(GuiGraphics g, Minecraft mc, Font font, int w, int h) {
        if (!(mc.hitResult instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) return;
        BlockPos p = bhr.getBlockPos();
        float[] r = Projector.bounds(new AABB(p));
        if (r != null) Draw.outline(g, (int) r[0], (int) r[1], (int) r[2], (int) r[3], 0xCCFFD400);
        String name = mc.level.getBlockState(p).getBlock().getName().getString();
        String pos = p.getX() + "  " + p.getY() + "  " + p.getZ();
        int pw = Math.max(font.width(name), font.width(pos)) + 12;
        int x = w / 2 + 14, y = h / 2 + 10;
        Draw.panel(g, x, y, pw, 26);
        g.drawString(font, name, x + 6, y + 4, 0xFF000000 | Draw.YELLOW);
        g.drawString(font, pos, x + 6, y + 14, 0xFFFFFFFF);
    }

    private static void trajectories(GuiGraphics g, Minecraft mc, float pt) {
        LocalPlayer p = mc.player;
        Item it = p.getMainHandItem().getItem();
        double speed, grav;
        if (it == Items.BOW) {
            if (!p.isUsingItem()) return;
            float f = p.getTicksUsingItem() / 20f;
            f = (f * f + f * 2f) / 3f;
            if (f < 0.1f) return;
            if (f > 1f) f = 1f;
            speed = f * 3.0; grav = 0.05;
        } else if (it == Items.CROSSBOW) { speed = 3.15; grav = 0.05;
        } else if (it == Items.TRIDENT) { speed = 2.5; grav = 0.05;
        } else if (it == Items.ENDER_PEARL || it == Items.SNOWBALL || it == Items.EGG) { speed = 1.5; grav = 0.03;
        } else if (it == Items.SPLASH_POTION || it == Items.LINGERING_POTION) { speed = 0.5; grav = 0.05;
        } else return;

        double yaw = Math.toRadians(p.getViewYRot(pt)), pit = Math.toRadians(p.getViewXRot(pt));
        Vec3 vel = new Vec3(-Math.sin(yaw) * Math.cos(pit), -Math.sin(pit), Math.cos(yaw) * Math.cos(pit)).scale(speed);
        Vec3 pos = p.getEyePosition(pt).subtract(0, 0.1, 0);

        List<Vec3> pts = new ArrayList<>();
        pts.add(pos);
        for (int i = 0; i < 120; i++) {
            Vec3 next = pos.add(vel);
            BlockHitResult hr = mc.level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hr.getType() != HitResult.Type.MISS) { pts.add(hr.getLocation()); break; }
            pts.add(next);
            pos = next;
            vel = vel.scale(0.99).subtract(0, grav, 0);
        }
        float[] prev = null;
        for (Vec3 v : pts) {
            float[] s = Projector.project(v.x, v.y, v.z);
            if (s != null && prev != null) Draw.line(g, prev[0], prev[1], s[0], s[1], 0xCCFFD400);
            prev = s;
        }
        if (prev != null) {
            int x = (int) prev[0], y = (int) prev[1];
            g.fill(x - 3, y - 3, x + 4, y + 4, 0xFFFFFFFF);
            Draw.outline(g, x - 4, y - 4, x + 5, y + 5, 0xFF000000);
        }
    }

    private static void waypoints(GuiGraphics g, Minecraft mc, Font font) {
        String dim = mc.level.dimension().toString();
        Vec3 eye = Projector.eye();
        for (Config.Waypoint wp : Config.waypoints()) {
            if (!dim.equals(wp.dim)) continue;
            float[] s = Projector.project(wp.x, wp.y + 1.0, wp.z);
            if (s == null) continue;
            int sx = (int) s[0], sy = (int) s[1];
            for (int i = -4; i <= 4; i++) {
                int half = 4 - Math.abs(i);
                g.fill(sx - half, sy + i, sx + half + 1, sy + i + 1, 0xFFFFD400);
            }
            double d = eye.distanceTo(new Vec3(wp.x, wp.y, wp.z));
            Draw.label(g, font, wp.name + "  " + (int) d + "m", sx, sy - 20, Draw.WHITE);
        }
    }

    private static void radar(GuiGraphics g, Minecraft mc, int w, float pt) {
        int size = 90, x0 = w - size - 4, y0 = 4, cx = x0 + size / 2, cy = y0 + size / 2;
        Draw.panel(g, x0, y0, size, size);
        g.fill(cx, y0 + 1, cx + 1, y0 + size, 0x33FFFFFF);
        g.fill(x0, cy, x0 + size, cy + 1, 0x33FFFFFF);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
        double yaw = Math.toRadians(mc.player.getViewYRot(pt));
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw), fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double range = 40, half = size / 2.0 - 3;
        Vec3 me = mc.player.getPosition(pt);
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Player) || e == mc.player) continue;
            Vec3 d = e.getPosition(pt).subtract(me);
            double sx = (d.x * rx + d.z * rz) / range * half, sy = -(d.x * fx + d.z * fz) / range * half;
            double len = Math.hypot(sx, sy);
            if (len > half) { sx *= half / len; sy *= half / len; }
            int px = cx + (int) sx, py = cy + (int) sy;
            g.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFFD400);
        }
    }
    private Overlay() {}
}
