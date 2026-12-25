package com.arwenclient.module.misc;

public class BypassManager {
    private boolean enabled = true;
    private float maxTurnSpeed = 0.55f;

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
        this.maxTurnSpeed = Math.max(0.05f, Math.min(1.0f, maxTurnSpeed));
    }

    public float clampTurnSpeed(float desired) {
        if (!enabled) {
            return desired;
        }
        return Math.max(0.05f, Math.min(maxTurnSpeed, desired));
    }
}
