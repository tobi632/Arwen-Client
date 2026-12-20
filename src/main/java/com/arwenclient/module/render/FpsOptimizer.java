package com.arwenclient.module.render;

import com.arwenclient.config.ArwenConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;

import java.lang.reflect.Method;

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
            Object option = mc.options.getParticles();
            Method getValueMethod = option.getClass().getMethod("getValue");
            Object current = getValueMethod.invoke(option);
            if (current == null) return;

            Object[] constants = current.getClass().getEnumConstants();
            if (constants == null) return;

            for (Object constant : constants) {
                String name = constant.toString().toUpperCase();
                if (name.contains("MINIMAL") || name.contains("DECREASED")) {
                    for (Method m : option.getClass().getMethods()) {
                        if (m.getName().equals("setValue") && m.getParameterCount() == 1) {
                            m.invoke(option, constant);
                            return;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
