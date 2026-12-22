package com.arwen.mixin;

import com.arwenclient.ArwenClientMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class ClientHudMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void arwen$renderHud(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (!ArwenClientMod.isEnabled()) {
            return;
        }
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.textRenderer != null) {
                context.drawTextWithShadow(client.textRenderer, "Arwen", 8, 8, 0x00FFAA);
            }
        } catch (Throwable ignored) {
        }
    }
}
