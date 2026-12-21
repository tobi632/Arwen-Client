package com.arwen.mixin;

import com.arwenclient.ArwenClientMod;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityHitboxMixin {
    @Inject(method = "getTargetingMargin", at = @At("RETURN"), cancellable = true)
    private void arwen$targetingMargin(CallbackInfoReturnable<Float> cir) {
        double extra = ArwenClientMod.getEffectiveHitboxSize();
        if (extra > 0.0) {
            cir.setReturnValue((float) (cir.getReturnValueF() + extra));
        }
    }
}

