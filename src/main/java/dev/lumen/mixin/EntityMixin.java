package dev.lumen.mixin;

import dev.lumen.Modules;
import dev.lumen.World;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void lumen$color(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this == World.target() && Modules.TARGET.is("Skin outline"))
            cir.setReturnValue(World.palette(Modules.TARGET, (System.currentTimeMillis() % 4000) / 4000f));
    }
}
