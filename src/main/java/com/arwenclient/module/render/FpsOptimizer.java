package com.arwenclient.module.render;

import com.arwenclient.config.ArwenConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;

public class FpsOptimizer {
    public static void apply(MinecraftClient mc) {
        if (mc == null || mc.options == null) return;
        ArwenConfig cfg = ArwenConfig.get();
        if (!cfg.fpsOptimizerEnabled) return;

        if (cfg.disableClouds) {
            trySetCloudRenderModeOff(mc);
        }
        if (cfg.disableEntityShadows) {
            trySetEntityShadows(mc, false);
        }
        if (cfg.disableAo) {
            trySetAmbientOcclusion(mc, false);
        }

        int clampedBlend = Math.max(0, Math.min(7, cfg.biomeBlendRadius));
        trySetBiomeBlendRadius(mc, clampedBlend);

        if (cfg.disableParticles) {
            trySetMinimalParticlesOption(mc);
        }
    }

    private static void trySetCloudRenderModeOff(MinecraftClient mc) {
        try {
            mc.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        } catch (Throwable ignored) {
        }
    }

    private static void trySetEntityShadows(MinecraftClient mc, boolean value) {
        try {
            mc.options.getEntityShadows().setValue(value);
        } catch (Throwable ignored) {
        }
    }

    private static void trySetAmbientOcclusion(MinecraftClient mc, boolean value) {
        try {
            mc.options.getAo().setValue(value);
        } catch (Throwable ignored) {
        }
    }

    private static void trySetBiomeBlendRadius(MinecraftClient mc, int radius) {
        try {
            mc.options.getBiomeBlendRadius().setValue(radius);
        } catch (Throwable ignored) {
        }
    }

    private static void trySetMinimalParticlesOption(MinecraftClient mc) {
        try {
            var option = mc.options.getParticles();
            Object current = option.getValue();
            Class<?> enumClass = current.getClass();
            Object[] constants = enumClass.getEnumConstants();
            if (constants == null) return;

            for (Object constant : constants) {
                String name = constant.toString().toUpperCase();
                if (name.contains("MINIMAL") || name.contains("DECREASED")) {
                    @SuppressWarnings("unchecked")
                    var castOption = (net.minecraft.client.option.SimpleOption<Object>) option;
                    castOption.setValue(constant);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }
}

