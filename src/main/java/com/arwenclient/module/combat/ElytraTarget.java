package com.arwenclient.module.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class ElytraTarget {
    public enum RotationMode {
        PREDICTIVE,
        DIRECT,
        SMOOTH
    }

    private boolean enabled = false;
    private RotationMode rotationMode = RotationMode.PREDICTIVE;
    private double range = 6.5;
    private double predictionTicks = 6.0; // Hedefin nereye gidecegini onceden tahmin etme
    private float turnSpeed = 0.45f;
    private LivingEntity currentTarget;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public RotationMode getRotationMode() {
        return rotationMode;
    }

    public void setRotationMode(RotationMode rotationMode) {
        this.rotationMode = rotationMode;
    }

    public double getRange() {
        return range;
    }

    public void setRange(double range) {
        this.range = Math.max(2.0, Math.min(16.0, range));
    }

    public double getPredictionTicks() {
        return predictionTicks;
    }

    public void setPredictionTicks(double predictionTicks) {
        this.predictionTicks = Math.max(0.0, Math.min(20.0, predictionTicks));
    }

    public float getTurnSpeed() {
        return turnSpeed;
    }

    public void setTurnSpeed(float turnSpeed) {
        this.turnSpeed = Math.max(0.05f, Math.min(1.0f, turnSpeed));
    }

    public LivingEntity getCurrentTarget() {
        return currentTarget;
    }

    public void tick(MinecraftClient client) {
        if (!enabled || client == null || client.player == null || client.world == null) {
            currentTarget = null;
            return;
        }
        if (!client.player.isGliding()) {
            currentTarget = null;
            return;
        }

        LivingEntity target = findBestTarget(client);
        currentTarget = target;
        if (target == null) {
            return;
        }

        Vec3d predictedPos = predictPosition(target, predictionTicks);
        aimAt(client.player, predictedPos);
    }

    private LivingEntity findBestTarget(MinecraftClient client) {
        LivingEntity best = null;
        double bestDistSq = range * range;

        for (Entity e : client.world.getEntities()) {
            if (!(e instanceof PlayerEntity player)) {
                continue;
            }
            if (player == client.player || !player.isAlive() || player.isSpectator()) {
                continue;
            }
            double distSq = client.player.squaredDistanceTo(player);
            if (distSq <= bestDistSq) {
                bestDistSq = distSq;
                best = player;
            }
        }
        return best;
    }

    private Vec3d predictPosition(LivingEntity target, double ticks) {
        Vec3d pos = target.getPos().add(0.0, target.getHeight() * 0.55, 0.0);
        Vec3d vel = target.getVelocity();
        double gravityDrop = target.isGliding() ? 0.0 : -0.02 * ticks;
        return pos.add(vel.x * ticks, vel.y * ticks + gravityDrop, vel.z * ticks);
    }

    private void aimAt(PlayerEntity self, Vec3d targetPos) {
        Vec3d eye = self.getEyePos();
        double dx = targetPos.x - eye.x;
        double dy = targetPos.y - eye.y;
        double dz = targetPos.z - eye.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        float targetPitch = (float) (-(MathHelper.atan2(dy, horiz) * (180.0 / Math.PI)));

        float factor = rotationMode == RotationMode.DIRECT ? 1.0f : turnSpeed;
        float newYaw = self.getYaw() + MathHelper.wrapDegrees(targetYaw - self.getYaw()) * factor;
        float newPitch = MathHelper.clamp(
                self.getPitch() + MathHelper.wrapDegrees(targetPitch - self.getPitch()) * factor,
                -90.0f,
                90.0f
        );

        self.setYaw(newYaw);
        self.setPitch(newPitch);
    }
}
