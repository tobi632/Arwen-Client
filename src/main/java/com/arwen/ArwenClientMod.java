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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;

public class ArwenClientMod implements ClientModInitializer {
    public static final ElytraTarget ELYTRA_TARGET = new ElytraTarget();
    private static KeyBinding openGuiKey;

    @Override
    public void onInitializeClient() {
        try {
            ArwenConfig cfg = ArwenConfig.get();
            syncConfig(cfg);

            openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.arwenclient.gui",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_SHIFT,
                    "category.arwenclient"
            ));

            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (client.player == null || client.world == null) return;

                while (openGuiKey.wasPressed()) {
                    client.setScreen(new ArwenGuiScreen(client.currentScreen));
                }

                ArwenConfig currentCfg = ArwenConfig.get();
                syncConfig(currentCfg);

                Entity target = selectBestElytraTarget(client, currentCfg.elytraTargetRange);
                ELYTRA_TARGET.tick(client, target);

                if (currentCfg.elytraTargetEnabled && currentCfg.elytraApplyRotation && target != null) {
                    applyRotationToPlayer(client, target);
                }

                try {
                    FpsOptimizer.apply(client);
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static double getEffectiveHitboxSize() {
        try {
            ArwenConfig cfg = ArwenConfig.get();
            if (cfg == null || !cfg.elytraTargetEnabled) {
                return 0.0;
            }
            return cfg.elytraPredict ? 0.25 : 0.0;
        } catch (Throwable ignored) {
            return 0.0;
        }
    }

    private static void syncConfig(ArwenConfig cfg) {
        if (cfg == null) return;
        ELYTRA_TARGET.enabled = cfg.elytraTargetEnabled;
        ELYTRA_TARGET.predict = cfg.elytraPredict ? 1.0f : 0.0f;
        ELYTRA_TARGET.visual = cfg.elytraVisual;
    }

    private static Entity selectBestElytraTarget(MinecraftClient mc, double maxRange) {
        if (mc.world == null || mc.player == null) return null;

        double maxDistSq = maxRange * maxRange;
        double bestScore = Double.MAX_VALUE;
        Entity bestTarget = null;

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || !(entity instanceof LivingEntity living)) continue;
            if (!living.isAlive() || !living.isGliding()) continue;

            double distSq = mc.player.squaredDistanceTo(entity);
            if (distSq > maxDistSq) continue;

            double score = Math.sqrt(distSq) + getYawDeltaToEntity(mc, entity) * 2.0;
            if (score < bestScore) {
                bestScore = score;
                bestTarget = entity;
            }
        }

        if (bestTarget != null) {
            return bestTarget;
        }

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.isAlive()) continue;
            double distSq = mc.player.squaredDistanceTo(player);
            if (distSq <= maxDistSq && distSq < bestScore) {
                bestScore = distSq;
                bestTarget = player;
            }
        }
        return bestTarget;
    }

    private static double getYawDeltaToEntity(MinecraftClient mc, Entity target) {
        double dx = target.getX() - mc.player.getX();
        double dz = target.getZ() - mc.player.getZ();
        float desiredYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        return Math.abs(MathHelper.wrapDegrees(desiredYaw - mc.player.getYaw()));
    }

    private static void applyRotationToPlayer(MinecraftClient mc, Entity target) {
        float[] rot = resolveRotation(mc, target);
        if (rot == null || rot.length < 2) return;

        float targetYaw = rot[0];
        float targetPitch = MathHelper.clamp(rot[1], -90.0f, 90.0f);

        float smoothedYaw = mc.player.getYaw() + MathHelper.wrapDegrees(targetYaw - mc.player.getYaw()) * 0.45f;
        float smoothedPitch = mc.player.getPitch() + (targetPitch - mc.player.getPitch()) * 0.45f;

        mc.player.setYaw(smoothedYaw);
        mc.player.setPitch(smoothedPitch);
    }

    private static float[] resolveRotation(MinecraftClient mc, Entity target) {
        try {
            Method m = ELYTRA_TARGET.getClass().getMethod("getRotationToTarget", MinecraftClient.class, Entity.class);
            Object res = m.invoke(ELYTRA_TARGET, mc, target);
            if (res instanceof float[] arr && arr.length >= 2) {
                return arr;
            }
        } catch (Throwable ignored) {
        }

        double dx = target.getX() - mc.player.getX();
        double dy = (target.getY() + target.getHeight() * 0.5) - (mc.player.getY() + mc.player.getEyeHeight(mc.player.getPose()));
        double dz = target.getZ() - mc.player.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)));
        return new float[]{yaw, pitch};
    }
}
