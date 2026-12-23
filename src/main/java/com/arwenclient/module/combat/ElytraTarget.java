package com.arwenclient.module.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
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

    private static final long LOCK_DURATION_MS = 450L;

    private boolean enabled = false;
    private RotationMode rotationMode = RotationMode.PREDICTIVE;
    private double range = 6.5;
    private double predictionTicks = 6.0;
    private float turnSpeed = 0.45f;

    // Yeni eklenen tam adli ozellikler
    private boolean lineOfSightCheck = true;
    private boolean stickyTargetLockMs = true;
    private boolean pingCompensationEnabled = true;
    private boolean attackFovGateEnabled = true;
    private boolean glideAssistEnabled = true;
    private float maxAttackAngleDeg = 28.0f;

    private LivingEntity currentTarget;
    private LivingEntity lockedTarget;
    private long targetLockUntilMs = 0L;
    private float lastAimAngleErrorDeg = 180.0f;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            clearTargetLock();
        }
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

    public boolean isLineOfSightCheck() {
        return lineOfSightCheck;
    }

    public void setLineOfSightCheck(boolean lineOfSightCheck) {
        this.lineOfSightCheck = lineOfSightCheck;
    }

    public boolean isStickyTargetLockMs() {
        return stickyTargetLockMs;
    }

    public void setStickyTargetLockMs(boolean stickyTargetLockMs) {
        this.stickyTargetLockMs = stickyTargetLockMs;
    }

    public boolean isPingCompensationEnabled() {
        return pingCompensationEnabled;
    }

    public void setPingCompensationEnabled(boolean pingCompensationEnabled) {
        this.pingCompensationEnabled = pingCompensationEnabled;
    }

    public boolean isAttackFovGateEnabled() {
        return attackFovGateEnabled;
    }

    public void setAttackFovGateEnabled(boolean attackFovGateEnabled) {
        this.attackFovGateEnabled = attackFovGateEnabled;
    }

    public boolean isGlideAssistEnabled() {
        return glideAssistEnabled;
    }

    public void setGlideAssistEnabled(boolean glideAssistEnabled) {
        this.glideAssistEnabled = glideAssistEnabled;
    }

    public float getMaxAttackAngleDeg() {
        return maxAttackAngleDeg;
    }

    public void setMaxAttackAngleDeg(float maxAttackAngleDeg) {
        this.maxAttackAngleDeg = Math.max(5.0f, Math.min(90.0f, maxAttackAngleDeg));
    }

    public LivingEntity getCurrentTarget() {
        return currentTarget;
    }

    public float getLastAimAngleErrorDeg() {
        return lastAimAngleErrorDeg;
    }

    public boolean isWithinAttackWindow(PlayerEntity self, LivingEntity target) {
        if (self == null || target == null || !target.isAlive()) {
            return false;
        }
        if (lineOfSightCheck && !self.canSee(target)) {
            return false;
        }
        if (!attackFovGateEnabled) {
            return true;
        }
        return lastAimAngleErrorDeg <= maxAttackAngleDeg;
    }

    public void tick(MinecraftClient client) {
        if (!enabled || client == null || client.player == null || client.world == null) {
            clearTargetLock();
            return;
        }
        if (!client.player.isGliding()) {
            clearTargetLock();
            return;
        }

        LivingEntity target = findBestTarget(client);
        currentTarget = target;
        if (target == null) {
            lastAimAngleErrorDeg = 180.0f;
            return;
        }

        double effectiveTicks = predictionTicks + (pingCompensationEnabled ? getEstimatedPingTicks(client) : 0.0);
        Vec3d predictedPos = predictPosition(target, effectiveTicks);
        aimAt(client.player, predictedPos);

        if (glideAssistEnabled) {
            applyGlideAssist(client.player, predictedPos);
        }
    }

    private void clearTargetLock() {
        currentTarget = null;
        lockedTarget = null;
        targetLockUntilMs = 0L;
        lastAimAngleErrorDeg = 180.0f;
    }

    private LivingEntity findBestTarget(MinecraftClient client) {
        long now = System.currentTimeMillis();

        if (stickyTargetLockMs && lockedTarget != null && now <= targetLockUntilMs) {
            if (isValidTarget(client, lockedTarget)) {
                return lockedTarget;
            }
            lockedTarget = null;
        }

        LivingEntity best = null;
        double bestScore = Double.POSITIVE_INFINITY;

        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof PlayerEntity player)) {
                continue;
            }
            if (!isValidTarget(client, player)) {
                continue;
            }

            double distSq = client.player.squaredDistanceTo(player);
            double hpPenalty = player.getHealth() * 0.35;
            double score = Math.sqrt(distSq) + hpPenalty;

            if (score < bestScore) {
                bestScore = score;
                best = player;
            }
        }

        if (best != null && stickyTargetLockMs) {
            lockedTarget = best;
            targetLockUntilMs = now + LOCK_DURATION_MS;
        }
        return best;
    }

    private boolean isValidTarget(MinecraftClient client, PlayerEntity player) {
        if (player == client.player || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        double maxDistSq = range * range;
        if (client.player.squaredDistanceTo(player) > maxDistSq) {
            return false;
        }
        return !lineOfSightCheck || client.player.canSee(player);
    }

    private double getEstimatedPingTicks(MinecraftClient client) {
        if (client.getNetworkHandler() == null || client.player == null) {
            return 0.0;
        }
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        if (entry == null) {
            return 0.0;
        }
        int latencyMs = Math.max(0, Math.min(600, entry.getLatency()));
        return (latencyMs / 50.0) * 0.5;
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

        float yawDiff = MathHelper.wrapDegrees(targetYaw - self.getYaw());
        float pitchDiff = MathHelper.clamp(targetPitch - self.getPitch(), -90.0f, 90.0f);
        lastAimAngleErrorDeg = (float) Math.sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff);

        float factor = rotationMode == RotationMode.DIRECT ? 1.0f : turnSpeed;
        float newYaw = self.getYaw() + yawDiff * factor;
        float newPitch = MathHelper.clamp(self.getPitch() + pitchDiff * factor, -90.0f, 90.0f);

        self.setYaw(newYaw);
        self.setPitch(newPitch);
    }

    private void applyGlideAssist(PlayerEntity self, Vec3d predictedPos) {
        Vec3d vel = self.getVelocity();
        Vec3d toTarget = predictedPos.subtract(self.getPos());
        double horizLen = Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z);
        if (horizLen < 0.001) {
            return;
        }
        double pull = 0.018;
        Vec3d nudgedVel = vel.add(
                (toTarget.x / horizLen) * pull,
                0.0,
                (toTarget.z / horizLen) * pull
        );
        double speed = nudgedVel.length();
        if (speed > 1.85) {
            nudgedVel = nudgedVel.multiply(1.85 / speed);
        }
        self.setVelocity(nudgedVel);
    }
}
