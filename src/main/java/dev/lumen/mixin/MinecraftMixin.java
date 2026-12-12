package dev.lumen.mixin;

import dev.lumen.Modules;
import dev.lumen.World;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void lumen$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity == World.target() && Modules.TARGET.is("Skin outline")) cir.setReturnValue(true);
    }
}
