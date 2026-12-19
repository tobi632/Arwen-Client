package com.arwen.mixin;

import com.arwen.ArwenClientMod;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityHitboxMixin {
	@Inject(method = "getTargetingMargin", at = @At("RETURN"), cancellable = true)
	private void arwen$expandTargetingMargin(CallbackInfoReturnable<Float> cir) {
		Entity self = (Entity) (Object) this;
		if (!ArwenClientMod.hitboxEnabled || ArwenClientMod.hitboxSize <= 0.0 || !(self instanceof LivingEntity)) {
			return;
		}
		float extra = (float) (ArwenClientMod.hitboxSize * 0.25);
		cir.setReturnValue(cir.getReturnValue() + extra);
	}
}
