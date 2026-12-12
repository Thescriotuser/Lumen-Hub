package dev.lumen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class Lumen implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Modules.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("lumen", "main"));
        KeyMapping open = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.lumen.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) if (mc.screen == null) mc.setScreen(new MenuScreen());
            World.tick(mc);
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("lumen", "hud"), Hud::render);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player == Minecraft.getInstance().player) World.hit(entity);
            return InteractionResult.PASS;
        });
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) ->
                !(Modules.BLOCK.on && Modules.BLOCK.is("Hide vanilla")));
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (g, delta) -> {
            if (Modules.CROSS.on) Crosshair.hud(g);
            else vanilla.render(g, delta);
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(World::render);
    }
}
