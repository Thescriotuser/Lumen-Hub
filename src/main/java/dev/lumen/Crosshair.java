package dev.lumen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

public final class Crosshair {
    private static final int C = 64, N = C * 2 + 1;
    private static float spread = 0;

    public static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        double speed = mc.player.getDeltaMovement().horizontalDistance();
        float target = Modules.CROSS.is("Move spread") && speed > .05 ? 6 : 0;
        spread += (target - spread) * .15f;
        draw(g, g.guiWidth() / 2f, g.guiHeight() / 2f);
    }

    /** Builds the shape as a pixel mask first, so translucent parts never overlap. */
    public static void draw(GuiGraphics g, float cx, float cy) {
        Modules.Module o = Modules.CROSS;
        int style = Math.round(o.get("Style")), size = Math.round(o.get("Size"));
        int gap = Math.round(o.get("Gap") + spread), th = Math.round(o.get("Thickness"));
        boolean[][] px = new boolean[N][N];
        int lo = -(th / 2), hi = lo + th;
        for (int y = -C; y <= C; y++)
            for (int x = -C; x <= C; x++) {
                boolean v = x >= lo && x < hi, h = y >= lo && y < hi, on = false;
                double d = Math.sqrt(x * x + y * y);
                int box = Math.max(Math.abs(x), Math.abs(y));
                switch (style) {
                    case 0 -> on = (h && Math.abs(x) >= gap && Math.abs(x) < gap + size) || (v && Math.abs(y) >= gap && Math.abs(y) < gap + size);
                    case 1 -> on = d <= size / 3.0 + .3;
                    case 2 -> on = d <= size + .3 && d > size - th + .3;
                    case 3 -> on = box <= size && box > size - th;
                    case 4 -> on = y >= 0 && y <= size && Math.abs(Math.abs(x) - y) < th / 2.0 + .3;
                    default -> on = Math.abs(Math.abs(x) - Math.abs(y)) < th / 2.0 + .3 && Math.abs(x) >= gap * .7 && Math.abs(x) < gap * .7 + size;
                }
                if (o.is("Center dot") && v && h) on = true;
                px[y + C][x + C] = on;
            }
        float a = o.get("Opacity");
        int color = o.is("Rainbow")
                ? ((int) (a * 255) << 24) | (Mth.hsvToRgb((System.currentTimeMillis() % 4000) / 4000f, .7f, 1) & 0xFFFFFF)
                : Draw.argb(a, (int) (o.get("Red") * 255), (int) (o.get("Green") * 255), (int) (o.get("Blue") * 255));
        float s = (float) Minecraft.getInstance().getWindow().getGuiScale();
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(1 / s, 1 / s);
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                if (px[y][x]) g.fill(x - C, y - C, x - C + 1, y - C + 1, color);
                else if (o.is("Outline") && near(px, x, y)) g.fill(x - C, y - C, x - C + 1, y - C + 1, Draw.argb(a * .7f, 0, 0, 0));
            }
        g.pose().popMatrix();
    }
    private static boolean near(boolean[][] px, int x, int y) {
        for (int j = Math.max(0, y - 1); j <= Math.min(N - 1, y + 1); j++)
            for (int i = Math.max(0, x - 1); i <= Math.min(N - 1, x + 1); i++)
                if (px[j][i]) return true;
        return false;
    }
}
