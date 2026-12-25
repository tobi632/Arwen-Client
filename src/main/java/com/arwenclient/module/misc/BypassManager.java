
package com.arwenclient.module.misc;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public final class BypassManager {

    public enum Profile {
        SAFE,
        BALANCED,
        STRICT
    }

    private boolean enabled = true;
    private Profile profile = Profile.BALANCED;
    private boolean jitterEnabled = true;

    public BypassManager() {
    }

    public synchronized boolean isEnabled() {
        return enabled;
    }

    public synchronized void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public synchronized Profile getProfile() {
        return profile;
    }

    public synchronized void setProfile(Profile profile) {
        this.profile = Objects.requireNonNull(profile);
    }

    public synchronized void cycleProfile() {
        Profile[] profiles = Profile.values();
        profile = profiles[(profile.ordinal() + 1) % profiles.length];
    }

    public synchronized boolean isJitterEnabled() {
        return jitterEnabled;
    }

    public synchronized void setJitterEnabled(boolean enabled) {
        this.jitterEnabled = enabled;
    }

    public synchronized long adjustDelayMs(long baseDelayMs) {

        if (baseDelayMs < 0) {
            throw new IllegalArgumentException(
                "Delay cannot be negative"
            );
        }

        if (!enabled) {
            return baseDelayMs;
        }

        long minimum = switch (profile) {
            case SAFE -> 250L;
            case BALANCED -> 80L;
            case STRICT -> 150L;
        };

        long delay = Math.max(baseDelayMs, minimum);

        if (jitterEnabled) {
            int jitter = switch (profile) {
                case SAFE -> 60;
                case BALANCED -> 20;
                case STRICT -> 35;
            };

            delay += ThreadLocalRandom.current()
                .nextInt(jitter + 1);
        }

        return delay;
    }

    public synchronized float clampTurnSpeed(float speed) {

        if (!Float.isFinite(speed)) {
            return 0.0f;
        }

        if (!enabled) {
            return speed;
        }

        float maximum = switch (profile) {
            case SAFE -> 0.28f;
            case BALANCED -> 0.50f;
            case STRICT -> 0.35f;
        };

        return Math.max(0.0f, Math.min(speed, maximum));
    }
}
