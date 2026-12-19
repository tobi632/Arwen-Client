package com.arwen.mixin;

import com.arwen.ArwenClientMod;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityHitboxMixin {
	@Inject(method = "getBoundingBox", at = @At("RETURN"), cancellable = true)
	private void arwen$expandHitbox(CallbackInfoReturnable<Box> cir) {
		Entity self = (Entity) (Object) this;
		Box expanded = ArwenClientMod.getExpandedHitbox(self, cir.getReturnValue());
		if (expanded != cir.getReturnValue()) {
			cir.setReturnValue(expanded);
		}
	}
}
