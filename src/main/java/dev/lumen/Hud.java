package dev.lumen;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class Hud {
    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        int y = 6;
        extra(g, mc);
        if (Modules.MARK.on) { pill(g, "LUMEN", 6, y); y += 18; }
        if (Modules.INFO.on) {
            pill(g, mc.getFps() + " fps", 6, y);
            pill(g, String.format("%.0f  %.0f  %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ()), 6, y + 18);
        }
        if (Modules.KEYS.on) {
            int bx = 6, by = g.guiHeight() - 70;
            key(g, "W", bx + 22, by, 20, mc.options.keyUp.isDown());
            key(g, "A", bx, by + 22, 20, mc.options.keyLeft.isDown());
            key(g, "S", bx + 22, by + 22, 20, mc.options.keyDown.isDown());
            key(g, "D", bx + 44, by + 22, 20, mc.options.keyRight.isDown());
            key(g, "SPACE", bx, by + 44, 64, mc.options.keyJump.isDown());
        }
    }
    private static final java.util.ArrayDeque<Long> clicks = new java.util.ArrayDeque<>();
    private static boolean held;
    private static void extra(GuiGraphics g, Minecraft mc) {
        long now = System.currentTimeMillis();
        boolean down = mc.options.keyAttack.isDown();
        if (down && !held) clicks.add(now);
        held = down;
        clicks.removeIf(c -> now - c > 1000);
        if (Modules.CPS.on) pill(g, clicks.size() + " CPS", g.guiWidth() - 52, 6);
        if (!Modules.ARMOR.on) return;
        int x = g.guiWidth() - 24, y = g.guiHeight() - 90;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = mc.player.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                Draw.round(g, x - 2, y - 2, 20, 20, 5, Draw.argb(.4f, 10, 10, 14));
                g.renderItem(stack, x, y);
                g.renderItemDecorations(mc.font, stack, x, y);
            }
            y += 22;
        }
    }
    private static void pill(GuiGraphics g, String s, int x, int y) {
        Draw.round(g, x, y, Minecraft.getInstance().font.width(s) + 12, 15, 5, Draw.argb(.45f, 10, 10, 14));
        Draw.text(g, s, x + 6, y + 4, .9f);
    }
    private static void key(GuiGraphics g, String s, int x, int y, int w, boolean down) {
        Draw.round(g, x, y, w, 20, 5, down ? Draw.white(.45f) : Draw.argb(.4f, 10, 10, 14));
        Draw.text(g, s, x + (w - Minecraft.getInstance().font.width(s)) / 2f, y + 6, .95f);
    }
}
