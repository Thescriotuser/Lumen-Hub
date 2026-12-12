package dev.lumen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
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
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(World::render);
    }
}
