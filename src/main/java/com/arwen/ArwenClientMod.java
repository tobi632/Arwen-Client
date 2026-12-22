package com.arwenclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.ParticlesMode;

public final class FpsOptimizer {
    private static int tickCounter = 0;

    private FpsOptimizer() {
    }

    public static void applySafePreset(MinecraftClient client) {
        if (client == null || client.options == null) {
            return;
        }
        GameOptions opts = client.options;
        opts.getEntityShadows().setValue(false);
        opts.getParticles().setValue(ParticlesMode.MINIMAL);
        opts.getAo().setValue(false);
        opts.getBobView().setValue(false);

        int view = opts.getViewDistance().getValue();
        if (view > 8) {
            opts.getViewDistance().setValue(8);
        }

        int sim = opts.getSimulationDistance().getValue();
        if (sim > 6) {
            opts.getSimulationDistance().setValue(6);
        }

        opts.write();
    }

    public static void onClientTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        tickCounter++;
        if (tickCounter < 200) {
            return;
        }
        tickCounter = 0;

        GameOptions opts = client.options;
        if (opts == null) {
            return;
        }
        if (opts.getParticles().getValue() != ParticlesMode.MINIMAL) {
            opts.getParticles().setValue(ParticlesMode.MINIMAL);
        }
    }
}
