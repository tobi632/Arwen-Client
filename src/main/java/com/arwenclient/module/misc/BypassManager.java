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
    private boolean rotInitialized = false;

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

    public void cycleMode() {
        Mode[] vals = Mode.values();
        this.mode = vals[(this.mode.ordinal() + 1) % vals.length];
    }

    public boolean canSendInventoryClick(long baseDelayMs, long lastActionMs) {
        if (!enabled) {
            return System.currentTimeMillis() - lastActionMs >= baseDelayMs;
        }
        long now = System.currentTimeMillis();
        pruneOldActions(now, 1000L);

        int maxPerSecond = switch (mode) {
            case LEGIT -> 4;
            case BALANCED -> 7;
            case AGGRESSIVE -> 12;
        };
        if (actionTimestamps.size() >= maxPerSecond) {
            return false;
        }

        long minFloor = switch (mode) {
            case LEGIT -> 180L;
            case BALANCED -> 70L;
            case AGGRESSIVE -> 25L;
        };
        long jitter = ThreadLocalRandom.current().nextLong(
                0L,
                switch (mode) {
                    case LEGIT -> 65L;
                    case BALANCED -> 30L;
                    case AGGRESSIVE -> 12L;
                }
        );
        return (now - lastActionMs) >= (Math.max(baseDelayMs, minFloor) + jitter);
    }

    public void recordAction() {
        actionTimestamps.addLast(System.currentTimeMillis());
    }

    public float[] smoothRotation(MinecraftClient client, float targetYaw, float targetPitch, float baseFactor) {
        if (!enabled || client == null || client.player == null) {
            return new float[]{targetYaw, targetPitch};
        }
        if (!rotInitialized) {
            lastYaw = client.player.getYaw();
            lastPitch = client.player.getPitch();
            rotInitialized = true;
        }

        float maxStepYaw = switch (mode) {
            case LEGIT -> 14.0f;
            case BALANCED -> 24.0f;
            case AGGRESSIVE -> 42.0f;
        };
        float maxStepPitch = switch (mode) {
            case LEGIT -> 10.0f;
            case BALANCED -> 18.0f;
            case AGGRESSIVE -> 32.0f;
        };

        float deltaYaw = MathHelper.wrapDegrees(targetYaw - lastYaw);
        float deltaPitch = MathHelper.clamp(targetPitch - lastPitch, -90.0f, 90.0f);
        float factor = MathHelper.clamp(baseFactor, 0.05f, 1.0f);

        float stepYaw = MathHelper.clamp(deltaYaw * factor, -maxStepYaw, maxStepYaw);
        float stepPitch = MathHelper.clamp(deltaPitch * factor, -maxStepPitch, maxStepPitch);

        float noise = ThreadLocalRandom.current().nextFloat() * 0.25f - 0.125f;
        lastYaw = MathHelper.wrapDegrees(lastYaw + stepYaw + noise);
        lastPitch = MathHelper.clamp(lastPitch + stepPitch + (noise * 0.5f), -90.0f, 90.0f);
        return new float[]{lastYaw, lastPitch};
    }

    public void tick(MinecraftClient client) {
        if (client == null || client.player == null) {
            rotInitialized = false;
            actionTimestamps.clear();
            return;
        }
        pruneOldActions(System.currentTimeMillis(), 1000L);
    }

    private void pruneOldActions(long now, long windowMs) {
        while (!actionTimestamps.isEmpty() && (now - actionTimestamps.peekFirst()) > windowMs) {
            actionTimestamps.pollFirst();
        }
    }
}
