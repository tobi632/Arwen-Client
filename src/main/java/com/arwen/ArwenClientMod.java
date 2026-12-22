package com.arwenclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ArwenClientMod implements ClientModInitializer {
    public static final String MOD_ID = "arwenclient";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static KeyBinding toggleKey;
    private static boolean enabled = true;

    @Override
    public void onInitializeClient() {
        try {
            toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.arwenclient.toggle",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_SHIFT,
                    "category.arwenclient"
            ));

            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (client.player == null || client.world == null || toggleKey == null) {
                    return;
                }
                while (toggleKey.wasPressed()) {
                    enabled = !enabled;
                    client.player.sendMessage(
                            Text.literal("ArwenClient: " + (enabled ? "ON" : "OFF")),
                            true
                    );
                }
            });

            LOGGER.info("ArwenClient initialized");
        } catch (Throwable t) {
            LOGGER.error("ArwenClient init failed", t);
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }
}
