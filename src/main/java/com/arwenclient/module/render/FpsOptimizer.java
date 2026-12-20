package com.arwenclient.module.render;

import com.arwenclient.config.ArwenConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.ParticlesMode;

public class FpsOptimizer {
    public static void apply(MinecraftClient mc) {
        if (mc == null || mc.options == null) return;
        ArwenConfig cfg = ArwenConfig.get();
        if (!cfg.fpsOptimizerEnabled) return;

        if (cfg.disableClouds) {
            mc.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        }
        if (cfg.disableEntityShadows) {
            mc.options.getEntityShadows().setValue(false);
        }
        if (cfg.disableAo) {
            mc.options.getAo().setValue(false);
        }
        if (cfg.disableParticles) {
            trySetMinimalParticles(mc);
        }

        int clampedBlend = Math.max(0, Math.min(7, cfg.biomeBlendRadius));
        mc.options.getBiomeBlendRadius().setValue(clampedBlend);
    }

    private static void trySetMinimalParticles(MinecraftClient mc) {
        try {
            mc.options.getParticles().setValue(ParticlesMode.MINIMAL);
        } catch (Throwable ignored) {
        }
    }
}
