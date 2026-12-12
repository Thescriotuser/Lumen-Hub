package dev.lumen;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;

public final class MotionBlur {
    public static void apply() {
        if (!Modules.BLUR.on) return;
        Minecraft mc = Minecraft.getInstance();
        int level = Math.round(Modules.BLUR.get("Strength"));
        PostChain chain = mc.getShaderManager().getPostChain(
                Identifier.fromNamespaceAndPath("lumen", "blur" + level), LevelTargetBundle.MAIN_TARGETS);
        if (chain != null) chain.process(mc.getMainRenderTarget(), GraphicsResourceAllocator.UNPOOLED);
    }
}
