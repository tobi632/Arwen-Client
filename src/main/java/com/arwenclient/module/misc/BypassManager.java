package com.arwenclient.module.misc;

import net.minecraft.util.math.MathHelper;

public class BypassManager {
    private boolean enabled = true;
    private float maxTurnSpeed = 0.55f;
    private long lastActionMs = 0L;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public float getMaxTurnSpeed() {
        return maxTurnSpeed;
    }

    public void setMaxTurnSpeed(float maxTurnSpeed) {
        this.maxTurnSpeed = MathHelper.clamp(maxTurnSpeed, 0.05f, 1.0f);
    }

    public float clampTurnSpeed(float desired) {
        if (!enabled) {
            return desired;
        }
        return MathHelper.clamp(desired, 0.05f, maxTurnSpeed);
    }

    public boolean isCooldownReady(long minDelayMs) {
        if (!enabled) {
            return true;
        }
        return (System.currentTimeMillis() - lastActionMs) >= minDelayMs;
    }

    public void markAction() {
        this.lastActionMs = System.currentTimeMillis();
    }

    public void reset() {
        this.lastActionMs = 0L;
    }
}
