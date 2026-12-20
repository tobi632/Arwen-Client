package com.arwenclient;

import com.arwenclient.config.ArwenConfig;
import com.arwenclient.gui.ArwenGuiScreen;
import com.arwenclient.module.combat.ElytraTarget;
import com.arwenclient.module.render.FpsOptimizer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;

public class ArwenClientMod implements ClientModInitializer {
    public static final ElytraTarget ELYTRA_TARGET = new ElytraTarget();
    public static final double ELYTRA_TARGET_RANGE = 64.0;

    private static KeyBinding openGuiKey;
    private static boolean lastFpsEnabled = false;
    private static boolean lastDisableClouds = false;
    private static boolean lastDisableShadows = false;
    private static boolean lastDisableParticles = false;

    @Override
    public void onInitializeClient() {
        ArwenConfig cfg = ArwenConfig.get();
        syncConfigToModules(cfg);

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.arwenclient.gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.arwenclient"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) {
                ELYTRA_TARGET.onDisable();
                return;
            }

            while (openGuiKey.wasPressed()) {
                client.setScreen(new ArwenGuiScreen(client.currentScreen));
            }

            ArwenConfig currentCfg = ArwenConfig.get();
            syncConfigToModules(currentCfg);

            Entity target = findNearestGlidingTarget(client, ELYTRA_TARGET_RANGE);
            ELYTRA_TARGET.tick(client, target);

            if (ELYTRA_TARGET.isActive(client, target)) {
                float[] rotation = ELYTRA_TARGET.getRotationToTarget(client, target);
                client.player.setYaw(rotation[0]);
                client.player.setPitch(rotation[1]);
            }

            if (fpsSettingsChanged(currentCfg)) {
                FpsOptimizer.apply(client);
                cacheFpsSettings(currentCfg);
            }
        });
    }

    private static void syncConfigToModules(ArwenConfig cfg) {
        ELYTRA_TARGET.enabled = cfg.elytraTargetEnabled;
        ELYTRA_TARGET.predict = cfg.elytraPredict;
        ELYTRA_TARGET.visual = cfg.elytraVisual;
        if (!cfg.elytraTargetEnabled) {
            ELYTRA_TARGET.onDisable();
        }
    }

    private static boolean fpsSettingsChanged(ArwenConfig cfg) {
        return cfg.fpsOptimizerEnabled != lastFpsEnabled
                || cfg.disableClouds != lastDisableClouds
                || cfg.disableEntityShadows != lastDisableShadows
                || cfg.disableParticles != lastDisableParticles;
    }

    private static void cacheFpsSettings(ArwenConfig cfg) {
        lastFpsEnabled = cfg.fpsOptimizerEnabled;
        lastDisableClouds = cfg.disableClouds;
        lastDisableShadows = cfg.disableEntityShadows;
        lastDisableParticles = cfg.disableParticles;
    }

    private static Entity findNearestGlidingTarget(MinecraftClient mc, double maxRange) {
        if (mc.world == null || mc.player == null) return null;

        double bestDistSq = maxRange * maxRange;
        Entity bestTarget = null;

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || !(entity instanceof LivingEntity living)) continue;
            if (!living.isAlive() || !living.isGliding()) continue;

            double distSq = mc.player.squaredDistanceTo(entity);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                bestTarget = entity;
            }
        }

        return bestTarget;
    }
}
