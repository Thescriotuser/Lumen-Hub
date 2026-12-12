package dev.lumen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class Draw {
    public static int white(float a) { return argb(a, 255, 255, 255); }
    public static int argb(float a, int r, int g, int b) {
        return (Math.max(0, Math.min(255, (int) (a * 255))) << 24) | (r << 16) | (g << 8) | b;
    }
    /** Anti-aliased rounded rectangle, drawn at real pixel resolution. */
    public static void round(GuiGraphics g, float x, float y, float w, float h, float rad, int color) {
        float s = (float) Minecraft.getInstance().getWindow().getGuiScale();
        g.pose().pushMatrix();
        g.pose().scale(1 / s, 1 / s);
        int x1 = Math.round(x * s), y1 = Math.round(y * s), x2 = Math.round((x + w) * s), y2 = Math.round((y + h) * s);
        int r = Math.min(Math.round(rad * s), Math.min((x2 - x1) / 2, (y2 - y1) / 2));
        g.fill(x1, y1 + r, x2, y2 - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            double inset = r - Math.sqrt(r * r - dy * dy);
            int in = (int) Math.ceil(inset);
            int edge = ((int) ((color >>> 24) * (in - inset)) << 24) | (color & 0xFFFFFF);
            for (int row : new int[]{y1 + i, y2 - 1 - i}) {
                g.fill(x1 + in, row, x2 - in, row + 1, color);
                if (in > 0) {
                    g.fill(x1 + in - 1, row, x1 + in, row + 1, edge);
                    g.fill(x2 - in, row, x2 - in + 1, row + 1, edge);
                }
            }
        }
        g.pose().popMatrix();
    }
    public static void text(GuiGraphics g, String s, float x, float y, float alpha) {
        if (alpha < .03f) return;
        g.drawString(Minecraft.getInstance().font, s, (int) x, (int) y, white(alpha), false);
    }
}
