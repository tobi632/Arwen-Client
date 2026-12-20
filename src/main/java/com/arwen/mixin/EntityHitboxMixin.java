package com.arwenclient.mixin;

import com.arwenclient.ArwenClientMod;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityHitboxMixin {
    @Inject(method = "getTargetingMargin", at = @At("RETURN"), cancellable = true)
    private void arwen$expandHitbox(CallbackInfoReturnable<Float> cir) {
        float extra = (float) (ArwenClientMod.getEffectiveHitboxSize() * 0.25);
        if (extra > 0.0f) {
            cir.setReturnValue(cir.getReturnValue() + extra);
        }
    }
}
