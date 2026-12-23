package com.arwenclient.module.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

public class AutoTotem {
    public enum Mode {
        SAFE(2000L),
        CPVP(1000L),
        HARD(1L);

        private final long defaultDelayMs;

        Mode(long defaultDelayMs) {
            this.defaultDelayMs = defaultDelayMs;
        }

        public long getDefaultDelayMs() {
            return defaultDelayMs;
        }
    }

    private boolean enabled = true;
    private Mode mode = Mode.CPVP;
    private long delayMs = 1000L; // 1 ms - 10000 ms (10 sn)
    private long lastActionTimeMs = 0L;
    private boolean lastHadTotem = false;
    private boolean instantAfterPop = true;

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
        this.delayMs = mode.getDefaultDelayMs();
    }

    public long getDelayMs() {
        return delayMs;
    }

    public void setDelayMs(long delayMs) {
        this.delayMs = Math.max(1L, Math.min(10_000L, delayMs));
    }

    public boolean isInstantAfterPop() {
        return instantAfterPop;
    }

    public void setInstantAfterPop(boolean instantAfterPop) {
        this.instantAfterPop = instantAfterPop;
    }

    public void tick(MinecraftClient client) {
        if (!enabled || client == null || client.player == null || client.interactionManager == null) {
            return;
        }
        if (client.currentScreen != null) {
            return;
        }

        PlayerInventory inv = client.player.getInventory();
        boolean hasOffhandTotem = inv.offHand.get(0).isOf(Items.TOTEM_OF_UNDYING);
        long now = System.currentTimeMillis();

        boolean poppedJustNow = lastHadTotem && !hasOffhandTotem;
        lastHadTotem = hasOffhandTotem;

        if (hasOffhandTotem) {
            return;
        }

        long effectiveDelay = (poppedJustNow && instantAfterPop) ? 1L : delayMs;
        if (now - lastActionTimeMs < effectiveDelay) {
            return;
        }

        int slot = findTotemSlot(inv);
        if (slot == -1) {
            return;
        }

        int syncId = client.player.playerScreenHandler.syncId;
        int containerSlot = slot < 9 ? slot + 36 : slot;

        client.interactionManager.clickSlot(syncId, containerSlot, 40, SlotActionType.SWAP, client.player);
        lastActionTimeMs = now;
    }

    private int findTotemSlot(PlayerInventory inv) {
        for (int i = 0; i < inv.main.size(); i++) {
            if (inv.main.get(i).isOf(Items.TOTEM_OF_UNDYING)) {
                return i;
            }
        }
        return -1;
    }
}
