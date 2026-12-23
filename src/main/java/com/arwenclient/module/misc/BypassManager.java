package com.arwenclient.module.misc;

import java.util.concurrent.ThreadLocalRandom;

public class BypassManager {
    public enum Profile {
        SAFE,
        BALANCED,
        STRICT
    }

    private boolean enabled = true;
    private Profile profile = Profile.BALANCED;
    private boolean jitterEnabled = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Profile getProfile() {
        return profile;
    }

    public void setProfile(Profile profile) {
        this.profile = profile;
    }

    public void cycleProfile() {
        Profile[] values = Profile.values();
        this.profile = values[(this.profile.ordinal() + 1) % values.length];
    }

    public boolean isJitterEnabled() {
        return jitterEnabled;
    }

    public void setJitterEnabled(boolean jitterEnabled) {
        this.jitterEnabled = jitterEnabled;
    }

    /**
     * Paket/islem gecikmesine profil ve insan benzeri kucuk sapma (jitter) ekler.
     */
    public long adjustDelayMs(long baseDelayMs) {
        if (!enabled) {
            return baseDelayMs;
        }
        long minFloor = switch (profile) {
            case STRICT -> 150L;
            case BALANCED -> 80L;
            case SAFE -> 250L;
        };
        long delay = Math.max(baseDelayMs, minFloor);
        if (jitterEnabled) {
            int spread = (profile == Profile.STRICT) ? 35 : (profile == Profile.SAFE ? 60 : 20);
            delay += ThreadLocalRandom.current().nextInt(0, spread + 1);
        }
        return delay;
    }

    /**
     * Ani kafa donuslerini yumusatmak icin kullanilabilecek ust sinir faktorunu dondurur.
     */
    public float clampTurnSpeed(float requested) {
        if (!enabled) {
            return requested;
        }
        float max = switch (profile) {
            case STRICT -> 0.35f;
            case BALANCED -> 0.50f;
            case SAFE -> 0.28f;
        };
        return Math.min(requested, max);
    }
}
