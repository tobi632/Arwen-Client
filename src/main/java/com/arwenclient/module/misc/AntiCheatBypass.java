package com.arwenclient.module.misc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

public final class AntiCheatBypass {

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

    private static final long WINDOW_MS = 1000L;

    public synchronized boolean isEnabled() {
        return enabled;
    }

    public synchronized void setEnabled(boolean enabled) {
        this.enabled = enabled;
        rotInitialized = false;
    }

    public synchronized Mode getMode() {
        return mode;
    }

    public synchronized void setMode(Mode mode) {
        this.mode = Objects.requireNonNull(mode, "mode");
    }

    public synchronized boolean canSendInventoryClick(
            long baseDelayMs,
            long lastActionMs) {

        if (baseDelayMs < 0) {
            return false;
        }

        long now = System.currentTimeMillis();

        if (!enabled) {
            return now - lastActionMs >= baseDelayMs;
        }

        pruneOldActions(now);

        int maxPerSecond = switch (mode) {
            case LEGIT -> 4;
            case BALANCED -> 7;
            case AGGRESSIVE -> 12;
        };

        if (actionTimestamps.size() >= maxPerSecond) {
            return false;
        }

        long minimumDelay = switch (mode) {
            case LEGIT -> 180L;
            case BALANCED -> 70L;
            case AGGRESSIVE -> 25L;
        };

        return now - lastActionMs >=
                Math.max(baseDelayMs, minimumDelay);
    }

    public synchronized void recordAction() {
        long now = System.currentTimeMillis();
        pruneOldActions(now);
        actionTimestamps.addLast(now);
    }

    public synchronized float[] smoothRotation(
            MinecraftClient client,
            float targetYaw,
            float targetPitch,
            float baseFactor) {

        if (!Float.isFinite(targetYaw)
                || !Float.isFinite(targetPitch)) {
            return new float[]{0.0f, 0.0f};
        }

        targetPitch = MathHelper.clamp(
                targetPitch, -90.0f, 90.0f);

        targetYaw = MathHelper.wrapDegrees(targetYaw);

        if (client == null || client.player == null) {
            return new float[]{targetYaw, targetPitch};
        }

        if (!enabled) {
            lastYaw = targetYaw;
            lastPitch = targetPitch;
            rotInitialized = true;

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

        float factor = Float.isFinite(baseFactor)
                ? MathHelper.clamp(baseFactor, 0.05f, 1.0f)
                : 0.1f;

        float deltaYaw =
                MathHelper.wrapDegrees(targetYaw - lastYaw);

        float deltaPitch = targetPitch - lastPitch;

        float stepYaw = MathHelper.clamp(
                deltaYaw * factor,
                -maxStepYaw,
                maxStepYaw
        );

        float stepPitch = MathHelper.clamp(
                deltaPitch * factor,
                -maxStepPitch,
                maxStepPitch
        );

        lastYaw = MathHelper.wrapDegrees(lastYaw + stepYaw);

        lastPitch = MathHelper.clamp(
                lastPitch + stepPitch,
                -90.0f,
                90.0f
        );

        return new float[]{lastYaw, lastPitch};
    }

    public synchronized void tick(MinecraftClient client) {

        if (client == null || client.player == null) {
            rotInitialized = false;
            actionTimestamps.clear();
            return;
        }

        pruneOldActions(System.currentTimeMillis());
    }

    private void pruneOldActions(long now) {

        while (!actionTimestamps.isEmpty()
                && now - actionTimestamps.peekFirst() >= WINDOW_MS) {

            actionTimestamps.pollFirst();
        }
    }
}

