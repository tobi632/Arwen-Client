package com.arwenclient;

import com.arwenclient.gui.ArwenClickGuiScreen;
import com.arwenclient.module.combat.AutoTotem;
import com.arwenclient.module.combat.ElytraTarget;
import com.arwenclient.module.combat.SwordAutoAttack;
import com.arwenclient.module.misc.AntiCheatBypass;
import com.arwenclient.module.misc.BypassManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ArwenClientMod implements ClientModInitializer {
    public static final String MOD_ID = "arwenclient";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final AutoTotem AUTO_TOTEM = new AutoTotem();
    public static final ElytraTarget ELYTRA_TARGET = new ElytraTarget();
    public static final BypassManager BYPASS = new BypassManager();
    public static final AntiCheatBypass ANTI_CHEAT_BYPASS = new AntiCheatBypass();
    public static final SwordAutoAttack SWORD_AUTO_ATTACK = new SwordAutoAttack();

    private static KeyBinding menuKey;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.arwenclient.menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.arwenclient"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) {
                return;
            }

            while (menuKey.wasPressed()) {
                client.setScreen(new ArwenClickGuiScreen());
            }

            AUTO_TOTEM.tick(client);
            ELYTRA_TARGET.tick(client);
            SWORD_AUTO_ATTACK.tick(client, ELYTRA_TARGET.getCurrentTarget(), 4.5);
            ANTI_CHEAT_BYPASS.tick(client);
        });

        LOGGER.info("ArwenClient initialized cleanly.");
    }
}
