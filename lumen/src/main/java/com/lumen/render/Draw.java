package com.lumen.render;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class Draw {
    public static final int YELLOW = 0xFFD400, WHITE = 0xFFFFFF, BLACK = 0x000000, GREY = 0x9A9A9A;

    public static int rgba(int rgb, float a) {
        int al = Math.max(0, Math.min(255, (int) (a * 255)));
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    public static int lerp(int c1, int c2, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
        int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
        int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return (r << 16) | (g << 8) | b;
    }

    public static void outline(GuiGraphics g, int x1, int y1, int x2, int y2, int argb) {
        g.fill(x1, y1, x2, y1 + 1, argb);
        g.fill(x1, y2 - 1, x2, y2, argb);
        g.fill(x1, y1, x1 + 1, y2, argb);
        g.fill(x2 - 1, y1, x2, y2, argb);
    }

    public static void line(GuiGraphics g, float x1, float y1, float x2, float y2, int argb) {
        float dx = x2 - x1, dy = y2 - y1;
        int steps = (int) Math.min(400, Math.max(Math.abs(dx), Math.abs(dy)));
        if (steps < 1) { g.fill((int) x1, (int) y1, (int) x1 + 2, (int) y1 + 2, argb); return; }
        for (int i = 0; i <= steps; i++) {
            int x = (int) (x1 + dx * i / steps), y = (int) (y1 + dy * i / steps);
            g.fill(x, y, x + 2, y + 2, argb);
        }
    }

    /** Black pill with a yellow underline and white/colored text, centered on cx. */
    public static void label(GuiGraphics g, Font f, String s, int cx, int y, int rgb) {
        int w = f.width(s);
        g.fill(cx - w / 2 - 3, y - 2, cx + w / 2 + 3, y + 10, rgba(BLACK, 0.65f));
        g.fill(cx - w / 2 - 3, y + 10, cx + w / 2 + 3, y + 11, rgba(YELLOW, 0.9f));
        g.drawString(f, s, cx - w / 2, y, 0xFF000000 | rgb);
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, rgba(0x0C0C0C, 0.75f));
        g.fill(x, y, x + w, y + 1, rgba(YELLOW, 1f));
    }
    private Draw() {}
}
