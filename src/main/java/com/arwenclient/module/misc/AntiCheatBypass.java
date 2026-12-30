package com.arwenclient.module.misc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ThreadLocalRandom;

public class AntiCheatBypass {
    public enum Mode {
        LEGIT,
        BALANCED,
        AGGRESSIVE
    }

    private boolean enabled = true;
    private Mode mode = Mode.BALANCED;

    private final Deque<Long> actionTimestamps = new ArrayDeque<>();
    private float lastYaw;
    private float lastPitch;
    private boolean rotationInitialized = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    public int getMaxActionsPerSecond() {
        return switch (mode) {
            case LEGIT -> 4;
            case BALANCED -> 7;
            case AGGRESSIVE -> 12;
        };
    }

    public long getMinActionDelayMs() {
        return switch (mode) {
            case LEGIT -> 180L;
            case BALANCED -> 75L;
            case AGGRESSIVE -> 30L;
        };
    }

    public float getMaxTurnSpeed() {
        return switch (mode) {
            case LEGIT -> 0.32f;
            case BALANCED -> 0.55f;
            case AGGRESSIVE -> 0.85f;
        };
    }

    public boolean canSendAction(long baseDelayMs, long lastActionMs) {
        long now = System.currentTimeMillis();
        if (!enabled) {
            return (now - lastActionMs) >= baseDelayMs;
        }

        pruneOldActions(now, 1000L);
        if (actionTimestamps.size() >= getMaxActionsPerSecond()) {
            return false;
        }

        long floor = Math.max(baseDelayMs, getMinActionDelayMs());
        long jitterBound = switch (mode) {
            case LEGIT -> 55L;
            case BALANCED -> 25L;
            case AGGRESSIVE -> 10L;
        };
        long jitter = ThreadLocalRandom.current().nextLong(0L, jitterBound);
        return (now - lastActionMs) >= (floor + jitter);
    }

    public boolean canSendInventoryClick(long baseDelayMs, long lastActionMs) {
        return canSendAction(baseDelayMs, lastActionMs);
    }

    public void recordAction() {
        if (!enabled) {
            return;
        }
        actionTimestamps.addLast(System.currentTimeMillis());
    }

    public float clampTurnSpeed(float desired) {
        if (!enabled) {
            return desired;
        }
        return MathHelper.clamp(desired, 0.05f, getMaxTurnSpeed());
    }

    public float[] smoothRotation(MinecraftClient client, float targetYaw, float targetPitch, float baseFactor) {
        if (!enabled || client == null || client.player == null) {
            return new float[]{targetYaw, targetPitch};
        }

        if (!rotationInitialized) {
            lastYaw = client.player.getYaw();
            lastPitch = client.player.getPitch();
            rotationInitialized = true;
        }

        float maxStepYaw = switch (mode) {
            case LEGIT -> 12.0f;
            case BALANCED -> 22.0f;
            case AGGRESSIVE -> 38.0f;
        };
        float maxStepPitch = switch (mode) {
            case LEGIT -> 9.0f;
            case BALANCED -> 16.0f;
            case AGGRESSIVE -> 28.0f;
        };

        float deltaYaw = MathHelper.wrapDegrees(targetYaw - lastYaw);
        float deltaPitch = MathHelper.clamp(targetPitch - lastPitch, -90.0f, 90.0f);
        float factor = MathHelper.clamp(baseFactor, 0.05f, getMaxTurnSpeed());

        float stepYaw = MathHelper.clamp(deltaYaw * factor, -maxStepYaw, maxStepYaw);
        float stepPitch = MathHelper.clamp(deltaPitch * factor, -maxStepPitch, maxStepPitch);

        float jitterScale = switch (mode) {
            case LEGIT -> 0.25f;
            case BALANCED -> 0.12f;
            case AGGRESSIVE -> 0.04f;
        };
        float noiseYaw = (ThreadLocalRandom.current().nextFloat() * 2.0f - 1.0f) * jitterScale;
        float noisePitch = (ThreadLocalRandom.current().nextFloat() * 2.0f - 1.0f) * (jitterScale * 0.5f);

        lastYaw = MathHelper.wrapDegrees(lastYaw + stepYaw + noiseYaw);
        lastPitch = MathHelper.clamp(lastPitch + stepPitch + noisePitch, -90.0f, 90.0f);
        return new float[]{lastYaw, lastPitch};
    }

    public void tick(MinecraftClient client) {
        if (client == null || client.player == null) {
            reset();
            return;
        }
        pruneOldActions(System.currentTimeMillis(), 1000L);
    }

    public void reset() {
        rotationInitialized = false;
        actionTimestamps.clear();
    }

    private void pruneOldActions(long now, long windowMs) {
        while (!actionTimestamps.isEmpty() && (now - actionTimestamps.peekFirst()) > windowMs) {
            actionTimestamps.pollFirst();
        }
    }
}
