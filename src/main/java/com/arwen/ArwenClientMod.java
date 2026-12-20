package com.arwenclient;

import com.arwenclient.config.ArwenConfig;
import com.arwenclient.gui.ArwenGuiScreen;
import com.arwenclient.module.combat.ElytraTarget;
import com.arwenclient.module.render.FpsOptimizer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class ArwenClientMod implements ClientModInitializer {
    public static final ElytraTarget ELYTRA_TARGET = new ElytraTarget();
    private static KeyBinding openGuiKey;

    @Override
    public void onInitializeClient() {
        ArwenConfig cfg = ArwenConfig.get();
        syncConfig(cfg);

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.arwenclient.gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.arwenclient"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;

            while (openGuiKey.wasPressed()) {
                client.setScreen(new ArwenGuiScreen(client.currentScreen));
            }

            ArwenConfig currentCfg = ArwenConfig.get();
            syncConfig(currentCfg);
            FpsOptimizer.apply(client);
        });
    }

    public static double getEffectiveHitboxSize() {
        ArwenConfig cfg = ArwenConfig.get();
        if (!cfg.elytraTargetEnabled) {
            return 0.0;
        }
        return Math.max(0.0, cfg.elytraPredict * 0.25);
    }

    private static void syncConfig(ArwenConfig cfg) {
        ELYTRA_TARGET.enabled = cfg.elytraTargetEnabled;
        ELYTRA_TARGET.predict = cfg.elytraPredict;
        ELYTRA_TARGET.visual = cfg.elytraVisual;
    }
}
