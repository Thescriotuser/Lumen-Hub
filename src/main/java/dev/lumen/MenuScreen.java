package dev.lumen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class MenuScreen extends Screen {
    private static final int W = 400, H = 250, TOP = 34, SIDE = 82, CARD_W = 72, CARD_H = 68, ROW = 20;
    private static String filter = "All";
    private float time = 0, scroll = 0, shown = 0, fit = 1;
    private boolean closing = false;
    private long last = System.nanoTime();
    private String search = "";
    private Modules.Module detail;
    private Modules.Setting dragging;
    private final java.util.Map<String, Float> hovers = new java.util.HashMap<>();
    private double hx, hy;
    private float frame;

    /** Eases from 0 to 1 while the mouse is over an element. */
    private float hover(String id, float x, float y, float w, float h) {
        float v = approach(hovers.getOrDefault(id, 0f), in(hx, hy, x, y, w, h) ? 1 : 0, frame);
        hovers.put(id, v);
        return v;
    }
    /** Clickable surface: darker than the menu behind it, lifts and glows on hover. */
    private void surface(GuiGraphics g, float x, float y, float w, float h, float rad, float hv, boolean sel, float a) {
        float up = hv * 1.5f;
        Draw.round(g, x - hv, y - up - hv, w + 2 * hv, h + 2 * hv, rad + 1, Draw.white(a * ((sel ? .28f : .07f) + .3f * hv)));
        int c = sel ? 48 : 9;
        Draw.round(g, x + 1 - hv, y + 1 - up - hv, w - 2 + 2 * hv, h - 2 + 2 * hv, rad, Draw.argb(a * .9f, c, c + 1, c + 8));
        if (hv > .01f) Draw.round(g, x + 1, y + 1 - up, w - 2, h - 2, rad, Draw.white(a * .07f * hv));
    }
    private void background(GuiGraphics g, int x, int y, float a) {
        Modules.Module o = Modules.MENU;
        int[][] themes = {{0x171A2B, 0x0B0C14}, {0x2B1459, 0x0E1A45}, {0x6F8FB5, 0x2E4466}, {0x6B2A55, 0x2A1538}, {0x0A0A0A, 0x000000}};
        int theme = Math.round(o.get("Theme"));
        int top = theme < 5 ? themes[theme][0]
                : ((int) (o.get("Red") * 255) << 16) | ((int) (o.get("Green") * 255) << 8) | (int) (o.get("Blue") * 255);
        int bottom = theme < 5 ? themes[theme][1] : (top >> 1) & 0x7F7F7F;
        int al = (int) (a * o.get("Opacity") * 255) << 24;
        Draw.round(g, x - 1, y - 1, W + 2, H + 2, 11, Draw.white(a * .18f));
        Draw.round(g, x, y, W, H, 10, al | bottom);
        for (int i = 0; i < 40; i++)    // soft vertical gradient
            g.fill(x + 3, y + 8 + i * 4, x + W - 3, y + 12 + i * 4, ((int) (a * (1 - i / 40f) * .6f * 255) << 24) | top);
        if (!o.is("Stars")) return;
        float t = (System.currentTimeMillis() % 600000L) / 1000f;
        for (int i = 0; i < 60; i++) {
            int sx = x + 6 + (int) ((i * 73.7f + t * (1 + i % 3)) % (W - 12)), sy = y + 6 + (int) ((i * 41.3f) % (H - 12));
            g.fill(sx, sy, sx + 1, sy + 1, Draw.white(a * (.15f + .45f * Math.max(0, (float) Math.sin(t * 2 + i)))));
        }
    }

    public MenuScreen() { super(Component.literal("Lumen")); }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private static float approach(float v, float to, float dt) { return v + (to - v) * (1 - (float) Math.exp(-14 * dt)); }
    private static boolean in(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
    private List<Modules.Module> visible() {
        List<Modules.Module> out = new ArrayList<>();
                for (Modules.Module m : Modules.ALL) {
            if (m == Modules.MENU) continue;
            if (!search.isEmpty() ? m.name.toLowerCase().contains(search.toLowerCase())
                    : filter.equals("All") || m.tab.equals(filter)) out.add(m);
        }
        return out;
    }
    private void open(Modules.Module m) { detail = m; scroll = 0; shown = 0; }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    @Override
    public void render(GuiGraphics g, int rawX, int rawY, float pt) {
        long now = System.nanoTime();
        float dt = Math.min(.05f, (now - last) / 1e9f);
        last = now;
        time = Math.max(0, Math.min(1, time + (closing ? -dt / .18f : dt / .25f)));
        if (closing && time <= 0) { minecraft.setScreen(null); return; }
        float a = 1 - (float) Math.pow(1 - time, 3);
        frame = dt;
        fit = Math.min(1, Math.min((width - 8f) / W, (height - 8f) / H));
        double mx = (rawX - width / 2f) / fit + width / 2f, my = (rawY - height / 2f) / fit + height / 2f;

        hx = mx;
        hy = my;
        g.fill(0, 0, width, height, Draw.argb(a * Modules.MENU.get("Screen dim"), 0, 0, 0));
        g.pose().pushMatrix();
        float sc = fit * (.9f + .1f * a);
        g.pose().translate(width / 2f, height / 2f + (1 - a) * 110);
        g.pose().scale(sc, sc);
        g.pose().translate(-width / 2f, -height / 2f);

        int x = left(), y = top();
        background(g, x, y, a);

        // top bar: brand, tabs, search, close
        Draw.text(g, "LUMEN", x + 12, y + 13, a);
        button(g, "Mods", x + SIDE, y + 8, 60, detail == null, a);
        button(g, "Settings", x + SIDE + 64, y + 8, 60, detail == Modules.MENU, a);
        surface(g, x + 214, y + 8, 154, 18, 6, hover("search", x + 214, y + 8, 154, 18), !search.isEmpty(), a);
        Draw.text(g, search.isEmpty() ? "Search..." : search + "_", x + 222, y + 13, a * (search.isEmpty() ? .4f : 1));
        surface(g, x + W - 26, y + 8, 18, 18, 6, hover("close", x + W - 26, y + 8, 18, 18), false, a);
        Draw.text(g, "x", x + W - 20, y + 12, a);
        g.fill(x + 8, y + TOP - 3, x + W - 8, y + TOP - 2, Draw.white(a * .1f));

        // sidebar
        Draw.text(g, "Filters", x + 16, y + TOP + 6, a * .5f);
        for (int i = 0; i < Modules.TABS.length; i++) {
            String t = Modules.TABS[i];
            float ry = y + TOP + 20 + i * 22;
            boolean sel = t.equals(filter) && detail == null;
            float hv = hover("side" + t, x + 8, ry, SIDE - 16, 18);
            surface(g, x + 8, ry, SIDE - 16, 18, 6, hv, sel, a);
            Draw.text(g, t, x + 16 + 3 * hv, ry + 5 - hv, a * (sel ? 1 : .65f + .35f * hv));
        }

        shown = approach(shown, 1, dt);
        g.enableScissor(x + SIDE, y + TOP, x + W - 4, y + H - 6);
        float content = detail == null ? grid(g, mx, my, a, dt) : settings(g, a * shown);
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, content - (H - TOP - 10)));
        g.pose().popMatrix();
    }

    private void button(GuiGraphics g, String s, float x, float y, float w, boolean sel, float a) {
        float hv = hover("button" + s + (int) x + "," + (int) y, x, y, w, 18);
        surface(g, x, y, w, 18, 6, hv, sel, a);
        Draw.text(g, s, x + (w - font.width(s)) / 2, y + 5 - 1.5f * hv, a * (sel ? 1 : .65f + .35f * hv));
    }
    private void pill(GuiGraphics g, float x, float y, float knob, float a) {
        Draw.round(g, x, y, 24, 11, 5.5f, Draw.white(a * (.15f + .6f * knob)));
        int c = knob > .5f ? 35 : 230;
        Draw.round(g, x + 1.5f + 13 * knob, y + 1.5f, 8, 8, 4, Draw.argb(a, c, c, c));
    }

    private float grid(GuiGraphics g, double mx, double my, float a, float dt) {
        int i = 0;
        for (Modules.Module m : visible()) {
            float cx = left() + SIDE + (i % 4) * (CARD_W + 6);
            float cy = top() + TOP + 4 + (i / 4) * (CARD_H + 6) - scroll + (1 - shown) * 8;
            i++;
            m.knob = approach(m.knob, m.on ? 1 : 0, dt);
            float al = a * shown;
            float hv = hover("card" + m.name, cx, cy, CARD_W, CARD_H);
            surface(g, cx, cy, CARD_W, CARD_H, 7, hv, false, al);
            cy -= 1.5f * hv;
            g.pose().pushMatrix();
            float ts = Math.min(1, (CARD_W - 8f) / font.width(m.name));
            g.pose().translate(cx + CARD_W / 2f, cy + 7);
            g.pose().scale(ts, ts);
            Draw.text(g, m.name, -font.width(m.name) / 2f, 0, al);
            g.pose().popMatrix();
            Icons.draw(g, m.name, cx + CARD_W / 2f, cy + 32, Draw.white(al * (.45f + .55f * m.knob)));
            pill(g, cx + CARD_W / 2f - 12, cy + CARD_H - 17, m.knob, al);
            if (!m.settings.isEmpty()) Draw.text(g, "...", cx + CARD_W - 12, cy + CARD_H - 17, al * .6f);
        }
        return ((i + 3) / 4) * (CARD_H + 6);
    }

    private float settings(GuiGraphics g, float a) {
        float x = left() + SIDE, y = top() + TOP + 4 - scroll;
        button(g, "< Back", x, y, 46, false, a);
        Draw.text(g, detail.name, x + 56, y + 5, a);
        if (detail != Modules.MENU) pill(g, x + 280, y + 4, detail.on ? 1 : 0, a);
        float cy = y + 26;
        if (detail == Modules.CROSS) {
            Draw.round(g, x, cy, 308, 66, 7, Draw.argb(a * .6f, 70, 90, 110));
            Crosshair.draw(g, x + 154, cy + 33);
            cy += 72;
        } else if (detail.settings.containsKey("Red")) {
            Draw.round(g, x, cy, 308, 8, 4, Draw.argb(a, (int) (detail.get("Red") * 255),
                    (int) (detail.get("Green") * 255), (int) (detail.get("Blue") * 255)));
            cy += 12;
        }
        if (detail.settings.isEmpty()) Draw.text(g, "No options for this mod yet.", x, cy + 6, a * .6f);
        for (Modules.Setting s : detail.settings.values()) {
            float hv = hover("row" + s.name, x, cy, 308, ROW - 3);
            Draw.round(g, x, cy, 308, ROW - 3, 5, Draw.argb(a * (.75f + .15f * hv), 9, 10, 18));
            if (hv > .01f) Draw.round(g, x, cy, 308, ROW - 3, 5, Draw.white(a * .07f * hv));
            Draw.text(g, s.name, x + 8, cy + 5, a * .85f);
            if (s.labels != null) button(g, s.labels[Math.round(s.val)], x + 220, cy, 80, s.val > 0, a);
            else {
                float f = (s.val - s.min) / (s.max - s.min);
                Draw.round(g, x + 120, cy + 7, 140, 3, 1.5f, Draw.white(a * .15f));
                Draw.round(g, x + 120, cy + 7, Math.max(3, 140 * f), 3, 1.5f, Draw.white(a * .8f));
                Draw.round(g, x + 116 + 140 * f - hv, cy + 4.5f - hv, 8 + 2 * hv, 8 + 2 * hv, 4 + hv, Draw.white(a));
                String v = s.step >= 1 ? "" + Math.round(s.val) : String.format(s.step < .01f ? "%.3f" : "%.2f", s.val);
                Draw.text(g, v, x + 272, cy + 5, a * .6f);
            }
            cy += ROW;
        }
        return cy + scroll - (top() + TOP);
    }

    private double localX(double v) { return (v - width / 2f) / fit + width / 2f; }
    private double localY(double v) { return (v - height / 2f) / fit + height / 2f; }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (closing) return false;
        double mx = localX(e.x()), my = localY(e.y());
        int x = left(), y = top();
        if (in(mx, my, x + W - 26, y + 6, 22, 22)) { onClose(); return true; }
        if (in(mx, my, x + SIDE, y + 8, 60, 18)) { open(null); return true; }
        if (in(mx, my, x + SIDE + 64, y + 8, 60, 18)) { open(Modules.MENU); return true; }
        for (int i = 0; i < Modules.TABS.length; i++)
            if (in(mx, my, x + 8, y + TOP + 20 + i * 22, SIDE - 16, 18)) {
                filter = Modules.TABS[i]; search = ""; open(null); return true;
            }
        if (!in(mx, my, x + SIDE, y + TOP, W - SIDE - 4, H - TOP - 6)) return true;
        if (detail == null) {
            int i = 0;
            for (Modules.Module m : visible()) {
                float cx = x + SIDE + (i % 4) * (CARD_W + 6), cy = y + TOP + 4 + (i / 4) * (CARD_H + 6) - scroll;
                i++;
                if (!in(mx, my, cx, cy, CARD_W, CARD_H)) continue;
                boolean onToggle = in(mx, my, cx + CARD_W / 2f - 16, cy + CARD_H - 21, 32, 19);
                if (onToggle || (m.settings.isEmpty() && e.button() == 0)) m.on = !m.on;
                else open(m);
                return true;
            }
            return true;
        }
        float px = x + SIDE, py = y + TOP + 4 - scroll;
        if (in(mx, my, px, py, 46, 18)) { open(null); return true; }
        if (detail != Modules.MENU && in(mx, my, px + 276, py, 32, 18)) { detail.on = !detail.on; return true; }
        float cy = py + 26 + (detail == Modules.CROSS ? 72 : detail.settings.containsKey("Red") ? 12 : 0);
        for (Modules.Setting s : detail.settings.values()) {
            if (s.labels != null && in(mx, my, px + 220, cy, 80, 18)) {
                int n = s.labels.length;
                s.val = (Math.round(s.val) + (e.button() == 1 ? n - 1 : 1)) % n;
                return true;
            }
            if (s.labels == null && in(mx, my, px + 112, cy, 156, ROW - 3)) { dragging = s; slide(mx); return true; }
            cy += ROW;
        }
        return true;
    }
    private void slide(double mx) {
        float f = (float) Math.max(0, Math.min(1, (mx - left() - SIDE - 120) / 140));
        float v = dragging.min + f * (dragging.max - dragging.min);
        dragging.val = Math.max(dragging.min, Math.min(dragging.max, Math.round(v / dragging.step) * dragging.step));
    }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging != null) slide(localX(e.x()));
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) { dragging = null; return true; }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (float) v * 16;
        return true;
    }
    @Override public boolean charTyped(CharacterEvent e) {
        if (search.length() < 20) {
            search += new String(Character.toChars(e.codepoint()));
            if (detail != null) open(null);
        }
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        if (e.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) { onClose(); return true; }
        if (e.key() == GLFW.GLFW_KEY_ESCAPE) { if (detail != null) open(null); else onClose(); return true; }
        if (e.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        return super.keyPressed(e);
    }
    @Override public void onClose() { closing = true; dragging = null; Modules.save(); }
}
