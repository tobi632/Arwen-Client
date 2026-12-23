package com.arwenclient.module.combat;

import com.arwenclient.ArwenClientMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;

public class SwordAutoAttack {
    private boolean enabled = true;
    private boolean autoSwapSword = true;
    private int previousSlot = -1;
    private long lastAttackMs = 0L;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isAutoSwapSword() {
        return autoSwapSword;
    }

    public void setAutoSwapSword(boolean autoSwapSword) {
        this.autoSwapSword = autoSwapSword;
    }

    public int findBestSwordSlot(PlayerInventory inv) {
        int bestSlot = -1;
        int bestScore = -1;

        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = inv.main.get(slot);
            if (stack.isEmpty() || !isSword(stack)) {
                continue;
            }
            int score = getSwordScore(stack);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = slot;
            }
        }
        return bestSlot;
    }

    private boolean isSword(ItemStack stack) {
        if (stack.isOf(Items.WOODEN_SWORD)
                || stack.isOf(Items.STONE_SWORD)
                || stack.isOf(Items.IRON_SWORD)
                || stack.isOf(Items.GOLDEN_SWORD)
                || stack.isOf(Items.DIAMOND_SWORD)
                || stack.isOf(Items.NETHERITE_SWORD)) {
            return true;
        }
        String path = Registries.ITEM.getId(stack.getItem()).getPath();
        return path.endsWith("_sword");
    }

    private int getSwordScore(ItemStack stack) {
        if (stack.isOf(Items.NETHERITE_SWORD)) return 600;
        if (stack.isOf(Items.DIAMOND_SWORD)) return 500;
        if (stack.isOf(Items.IRON_SWORD)) return 400;
        if (stack.isOf(Items.STONE_SWORD)) return 300;
        if (stack.isOf(Items.GOLDEN_SWORD)) return 250;
        if (stack.isOf(Items.WOODEN_SWORD)) return 200;
        return 150;
    }

    public void tick(MinecraftClient client, LivingEntity target, double maxRange) {
        if (!enabled || client == null || client.player == null || client.interactionManager == null) {
            restoreSlotIfNeeded(client);
            return;
        }
        if (client.currentScreen != null || target == null || !target.isAlive()) {
            restoreSlotIfNeeded(client);
            return;
        }

        double distSq = client.player.squaredDistanceTo(target);
        if (distSq > maxRange * maxRange) {
            restoreSlotIfNeeded(client);
            return;
        }

        PlayerInventory inv = client.player.getInventory();
        int swordSlot = findBestSwordSlot(inv);
        if (swordSlot == -1) {
            return;
        }

        if (autoSwapSword && inv.selectedSlot != swordSlot) {
            if (previousSlot == -1) {
                previousSlot = inv.selectedSlot;
            }
            inv.selectedSlot = swordSlot;
        }

        // 1.9+ combat cooldown uyumu (yaklasik tam sarj / dengeli vurus araligi)
        float cooldown = client.player.getAttackCooldownProgress(0.5f);
        if (cooldown < 0.92f) {
            return;
        }

        long now = System.currentTimeMillis();
        long minIntervalMs = ArwenClientMod.ANTI_CHEAT_BYPASS.getMode().name().equals("LEGIT") ? 650L : 560L;
        if (now - lastAttackMs < minIntervalMs) {
            return;
        }

        if (!ArwenClientMod.ANTI_CHEAT_BYPASS.canSendInventoryClick(minIntervalMs, lastAttackMs)) {
            return;
        }

        client.interactionManager.attackEntity(client.player, target);
        client.player.swingHand(Hand.MAIN_HAND);
        ArwenClientMod.ANTI_CHEAT_BYPASS.recordAction();
        lastAttackMs = now;
    }

    private void restoreSlotIfNeeded(MinecraftClient client) {
        if (client == null || client.player == null || previousSlot == -1) {
            return;
        }
        PlayerInventory inv = client.player.getInventory();
        if (previousSlot >= 0 && previousSlot < 9) {
            inv.selectedSlot = previousSlot;
        }
        previousSlot = -1;
    }
}
