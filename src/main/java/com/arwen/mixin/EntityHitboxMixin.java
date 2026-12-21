package com.arwen.mixin;

import com.arwenclient.ArwenClientMod;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityHitboxMixin {
    @Inject(method = "getBoundingBox()Lnet/minecraft/util/math/Box;", at = @At("RETURN"), cancellable = true)
    private void arwen$expandBoundingBox(CallbackInfoReturnable<Box> cir) {
        if (!((Object) this instanceof LivingEntity living) || !living.isGliding()) {
            return;
        }
        double extra = ArwenClientMod.getEffectiveHitboxSize();
        if (extra > 0.0) {
            cir.setReturnValue(cir.getReturnValue().expand(extra));
        }
    }
}

