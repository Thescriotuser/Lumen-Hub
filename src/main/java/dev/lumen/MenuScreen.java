package dev.lumen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class MenuScreen extends Screen {
    private static final int W = 270, H = 230, ROW = 22, SET = 18;
    private static String tab = "Cosmetics";
    private float time = 0, scroll = 0, tabX = -1;
    private boolean closing = false;
    private long last = System.nanoTime();
    private Modules.Setting dragging;

    public MenuScreen() { super(Component.literal("Lumen")); }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private static float approach(float v, float target, float dt) {
        return v + (target - v) * (1 - (float) Math.exp(-14 * dt));
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.nanoTime();
        float dt = Math.min(.05f, (now - last) / 1e9f);
        last = now;
        time = Math.max(0, Math.min(1, time + (closing ? -dt / .18f : dt / .25f)));
        if (closing && time <= 0) { minecraft.setScreen(null); return; }
        float a = 1 - (float) Math.pow(1 - time, 3);

        g.fill(0, 0, width, height, Draw.argb(a * .35f, 0, 0, 0));
        g.pose().pushMatrix();
        float sc = .9f + .1f * a;
        g.pose().translate(width / 2f, height / 2f + (1 - a) * 12);
        g.pose().scale(sc, sc);
        g.pose().translate(-width / 2f, -height / 2f);

        int x = left(), y = top();
        Draw.round(g, x - 1, y - 1, W + 2, H + 2, 11, Draw.white(a * .12f));
        Draw.round(g, x, y, W, H, 10, Draw.argb(a * .82f, 14, 15, 20));
        Draw.text(g, "LUMEN", x + 12, y + 10, a);
        Draw.text(g, "R-Shift to close", x + W - 12 - font.width("R-Shift to close"), y + 10, a * .4f);

        float tw = (W - 16) / (float) Modules.TABS.length;
        int sel = java.util.Arrays.asList(Modules.TABS).indexOf(tab);
        tabX = tabX < 0 ? sel : approach(tabX, sel, dt);
        Draw.round(g, x + 8 + tabX * tw, y + 25, tw, 18, 6, Draw.white(a * .14f));
        for (int i = 0; i < Modules.TABS.length; i++) {
            String t = Modules.TABS[i];
            Draw.text(g, t, x + 8 + i * tw + (tw - font.width(t)) / 2, y + 30, a * (t.equals(tab) ? 1 : .5f));
        }

        g.enableScissor(x, y + 48, x + W, y + H - 6);
        float cy = y + 50 - scroll, content = 0;
        for (Modules.Module m : Modules.ALL) {
            if (!m.tab.equals(tab)) continue;
            m.anim = approach(m.anim, m.open ? 1 : 0, dt);
            m.knob = approach(m.knob, m.on ? 1 : 0, dt);
            float h = ROW + m.settings.size() * SET * m.anim;
            Draw.round(g, x + 8, cy, W - 16, h, 6, Draw.white(a * .07f));
            Draw.text(g, m.name, x + 18, cy + 7, a * (.55f + .45f * m.knob));
            if (!m.settings.isEmpty()) Draw.text(g, m.open ? "-" : "+", x + W - 56, cy + 7, a * .6f);
            Draw.round(g, x + W - 40, cy + 6, 22, 10, 5, Draw.white(a * (.15f + .5f * m.knob)));
            Draw.round(g, x + W - 39 + 12 * m.knob, cy + 7, 8, 8, 4, Draw.argb(a, m.knob > .5f ? 30 : 230, m.knob > .5f ? 32 : 230, m.knob > .5f ? 40 : 235));
            if (m.anim > .02f) {
                int i = 0;
                for (Modules.Setting s : m.settings.values()) {
                    float sy = cy + ROW + i++ * SET;
                    if (sy + 10 > cy + h) break;
                    Draw.text(g, s.name, x + 22, sy + 3, a * m.anim * .7f);
                    float f = (s.val - s.min) / (s.max - s.min);
                    Draw.round(g, x + 112, sy + 6, 100, 3, 1.5f, Draw.white(a * m.anim * .15f));
                    Draw.round(g, x + 112, sy + 6, Math.max(3, 100 * f), 3, 1.5f, Draw.white(a * m.anim * .8f));
                    Draw.round(g, x + 109 + 100 * f, sy + 4, 7, 7, 3.5f, Draw.white(a * m.anim));
                    Draw.text(g, s.step >= 1 ? "" + Math.round(s.val) : String.format("%.2f", s.val), x + 222, sy + 3, a * m.anim * .5f);
                }
            }
            cy += h + 4;
            content += h + 4;
        }
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, content - (H - 56)));
        g.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (closing) return false;
        double mx = e.x(), my = e.y();
        int x = left(), y = top();
        if (mx < x || mx > x + W || my < y || my > y + H) return false;
        if (my >= y + 25 && my <= y + 43) {
            int i = (int) ((mx - x - 8) / ((W - 16) / (float) Modules.TABS.length));
            if (i >= 0 && i < Modules.TABS.length) { tab = Modules.TABS[i]; scroll = 0; }
            return true;
        }
        if (my < y + 48 || my > y + H - 6) return true;
        float cy = y + 50 - scroll;
        for (Modules.Module m : Modules.ALL) {
            if (!m.tab.equals(tab)) continue;
            float h = ROW + m.settings.size() * SET * m.anim;
            if (my >= cy && my < cy + ROW) {
                if (mx >= x + W - 44 || m.settings.isEmpty()) m.on = !m.on;
                else m.open = !m.open;
                return true;
            }
            if (m.open && my >= cy + ROW && my < cy + h) {
                int i = (int) ((my - cy - ROW) / SET), j = 0;
                for (Modules.Setting s : m.settings.values())
                    if (j++ == i && mx >= x + 105 && mx <= x + 220) { dragging = s; slide(mx); }
                return true;
            }
            cy += h + 4;
        }
        return true;
    }
    private void slide(double mx) {
        float f = (float) Math.max(0, Math.min(1, (mx - left() - 112) / 100));
        float v = dragging.min + f * (dragging.max - dragging.min);
        dragging.val = Math.max(dragging.min, Math.min(dragging.max, Math.round(v / dragging.step) * dragging.step));
    }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging != null) slide(e.x());
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) { dragging = null; return true; }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (float) v * 14;
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        if (e.key() == GLFW.GLFW_KEY_RIGHT_SHIFT || e.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(e);
    }
    @Override public void onClose() { closing = true; dragging = null; Modules.save(); }
}
