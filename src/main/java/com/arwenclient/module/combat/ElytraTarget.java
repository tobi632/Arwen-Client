package com.arwenclient.module.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class ElytraTarget {
    public enum RotationMode {
        SHARP,
        SMOOTH
    }

    public boolean enabled = true;
    public float predict = 2.0f;
    public RotationMode rotationMode = RotationMode.SHARP;
    public boolean autoNauq = true;
    public int nauqDelay = 250;
    public float nauqMaxSpeed = 0.9f;
    public boolean visual = true;

    private volatile Box cachedBox;
    private long lastNauqTime = 0L;

    public Box getPredictedBox() {
        return cachedBox;
    }

    public void onDisable() {
        cachedBox = null;
    }

    public boolean isActive(MinecraftClient mc, Entity target) {
        if (!enabled || mc.player == null || mc.world == null) return false;
        if (target == null || !target.isAlive()) return false;
        if (!mc.player.isGliding()) return false;
        return target instanceof LivingEntity living && living.isGliding();
    }

    public void tick(MinecraftClient mc, Entity target) {
        if (!isActive(mc, target)) {
            cachedBox = null;
            return;
        }

        double dx = target.getX() - target.prevX;
        double dy = target.getY() - target.prevY;
        double dz = target.getZ() - target.prevZ;
        double realSpeed = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (realSpeed <= 0.45) {
            cachedBox = null;
            return;
        }

        int latency = 50;
        if (mc.getNetworkHandler() != null) {
            PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null) {
                latency = MathHelper.clamp(entry.getLatency(), 5, 300);
            }
        }

        double pingTicks = latency / 50.0;
        double effectiveOffset = realSpeed * pingTicks * predict;

        Vec3d delta = new Vec3d(dx / realSpeed, dy / realSpeed, dz / realSpeed)
                .multiply(effectiveOffset);

        cachedBox = target.getBoundingBox().offset(delta);

        if (autoNauq && realSpeed <= nauqMaxSpeed) {
            long now = System.currentTimeMillis();
            if (now - lastNauqTime >= nauqDelay) {
                lastNauqTime = now;
            }
        }
    }

    public float[] getRotationToTarget(MinecraftClient mc, Entity target) {
        Vec3d aimPos = (cachedBox != null) ? cachedBox.getCenter() : target.getBoundingBox().getCenter();
        Vec3d eyePos = mc.player.getEyePos();

        double diffX = aimPos.x - eyePos.x;
        double diffY = aimPos.y - eyePos.y;
        double diffZ = aimPos.z - eyePos.z;
        double diffXZ = Math.sqrt(diffX * diffX + diffZ * diffZ);

        float targetYaw = (float) Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0f;
        float targetPitch = (float) -Math.toDegrees(Math.atan2(diffY, diffXZ));

        if (rotationMode == RotationMode.SHARP) {
            return new float[]{targetYaw, targetPitch};
        }

        float yaw = mc.player.getYaw() + MathHelper.wrapDegrees(targetYaw - mc.player.getYaw()) * 0.35f;
        float pitch = mc.player.getPitch() + (targetPitch - mc.player.getPitch()) * 0.35f;
        return new float[]{yaw, pitch};
    }
}
