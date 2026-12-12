package com.lumen.gui;

import com.lumen.config.Config;
import com.lumen.module.Module;
import com.lumen.module.Modules;
import com.lumen.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

public class ClickGui extends Screen {
    private static final int W = 440, H = 300, SIDE = 112, ROW = 28, GAP = 4;
    private static final float OPEN_NS = 220e6f, CLOSE_NS = 150e6f;

    private final long openAt = System.nanoTime();
    private long closeAt = -1;
    private Module.Category tab = Module.Category.RENDER;
    private final Map<Object, Float> anim = new HashMap<>();
    private boolean prevDown = true; // ignore the press that may still be held when opening

    public ClickGui() { super(Component.literal("Lumen")); }

    @Override public boolean isPauseScreen() { return false; }

    public void beginClose() { if (closeAt < 0) closeAt = System.nanoTime(); }

    @Override public void tick() {
        if (closeAt >= 0 && System.nanoTime() - closeAt > CLOSE_NS) Minecraft.getInstance().setScreen(null);
    }

    private float progress() {
        long now = System.nanoTime();
        float t = Math.min(1f, (now - openAt) / OPEN_NS);
        float a = 1f - (float) Math.pow(1f - t, 3);
        if (closeAt >= 0) {
            float c = Math.min(1f, (now - closeAt) / CLOSE_NS);
            a *= 1f - c * c;
        }
        return a;
    }

    private float approach(Object key, float target, float speed) {
        float v = anim.getOrDefault(key, 0f);
        v += (target - v) * speed;
        anim.put(key, v);
        return v;
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float a = progress();

        long win = GLFW.glfwGetCurrentContext();
        boolean down = win != 0 && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean click = down && !prevDown && closeAt < 0;
        prevDown = down;
        if (a <= 0.01f) return;
        boolean text = a > 0.1f;

        int x0 = (width - W) / 2, y0 = (height - H) / 2 + (int) ((1f - a) * 16);

        g.fill(0, 0, width, height, Draw.rgba(Draw.BLACK, 0.40f * a));
        g.fill(x0 - 1, y0 - 1, x0 + W + 1, y0 + H + 1, Draw.rgba(Draw.YELLOW, 0.35f * a));
        g.fill(x0, y0, x0 + W, y0 + H, Draw.rgba(0x0C0C0C, 0.94f * a));
        g.fill(x0, y0, x0 + W, y0 + 2, Draw.rgba(Draw.YELLOW, a));
        g.fill(x0, y0 + 2, x0 + SIDE, y0 + H, Draw.rgba(0x141414, 0.9f * a));

        if (text) {
            g.drawString(font, "LUMEN", x0 + 14, y0 + 14, 0xFF000000 | Draw.YELLOW);
            g.drawString(font, "visual client", x0 + 14, y0 + 26, 0xFF000000 | Draw.GREY);
        }

        // --- tabs ---
        int i = 0;
        for (Module.Category c : Module.Category.values()) {
            int tx = x0 + 8, ty = y0 + 52 + i * 26, tw = SIDE - 16, th = 22;
            boolean hover = inside(mx, my, tx, ty, tw, th) && closeAt < 0;
            float hv = approach(c, hover ? 1f : 0f, 0.25f);
            boolean sel = c == tab;
            int bg = sel ? Draw.rgba(Draw.YELLOW, 0.16f * a) : Draw.rgba(Draw.WHITE, 0.08f * hv * a);
            g.fill(tx, ty, tx + tw, ty + th, bg);
            int bar = sel ? 3 : (int) (hv * 3);
            if (bar > 0) g.fill(tx, ty, tx + bar, ty + th, Draw.rgba(Draw.YELLOW, a));
            if (text) {
                int col = sel ? Draw.YELLOW : Draw.lerp(Draw.GREY, Draw.WHITE, hv);
                g.drawString(font, c.label, tx + 10 + (int) (hv * 2), ty + 7, 0xFF000000 | col);
            }
            if (hover && click) tab = c;
            i++;
        }

        // --- module rows ---
        int cx = x0 + SIDE + 12, cw = W - SIDE - 24;
        if (text) g.drawString(font, tab.label.toUpperCase(), cx, y0 + 16, 0xFFFFFFFF);
        int ry = y0 + 36;
        for (Module m : Modules.ALL) {
            if (m.category != tab) continue;
            boolean hover = inside(mx, my, cx, ry, cw, ROW) && closeAt < 0;
            float hv = approach(m, hover ? 1f : 0f, 0.25f);
            float on = approach(m.name + "#on", m.isEnabled() ? 1f : 0f, 0.3f);

            g.fill(cx, ry, cx + cw, ry + ROW, Draw.rgba(Draw.lerp(0x181818, 0x2A2508, hv), (0.85f) * a));
            int bar = (int) (hv * 3) + (m.isEnabled() ? 2 : 0);
            if (bar > 0) g.fill(cx, ry, cx + bar, ry + ROW, Draw.rgba(Draw.YELLOW, a));

            if (text) {
                g.drawString(font, m.name, cx + 12, ry + 5, 0xFF000000 | Draw.lerp(Draw.WHITE, Draw.YELLOW, hv));
                g.drawString(font, m.description, cx + 12, ry + 16, 0xFF000000 | Draw.GREY);
            }
            // switch
            int sx = cx + cw - 38, sy = ry + 8;
            g.fill(sx, sy, sx + 26, sy + 12, Draw.rgba(Draw.lerp(0x2B2B2B, Draw.YELLOW, on), a));
            int kx = sx + 2 + (int) (on * 14);
            g.fill(kx, sy + 2, kx + 8, sy + 10, Draw.rgba(on > 0.5f ? Draw.BLACK : Draw.WHITE, a));

            if (hover && click) { m.toggle(); Config.save(); }
            ry += ROW + GAP;
        }

        if (text) g.drawString(font, "RSHIFT to close   |   /wp add <name>", x0 + SIDE + 14, y0 + H - 14, 0xFF000000 | Draw.GREY);

        glow(g, mx, my, a);
    }

    /** Low-opacity radial glow: stacked translucent discs (alpha ~2.4% each). */
    private void glow(GuiGraphics g, int mx, int my, float a) {
        int alpha = Math.max(1, (int) (6 * a));
        int color = (alpha << 24) | Draw.YELLOW;
        for (int layer = 0; layer < 14; layer++) {
            int r = 10 + layer * 4;
            for (int dy = -r; dy < r; dy += 2) {
                int hw = (int) Math.sqrt((double) r * r - (double) dy * dy);
                g.fill(mx - hw, my + dy, mx + hw, my + dy + 2, color);
            }
        }
    }
}
