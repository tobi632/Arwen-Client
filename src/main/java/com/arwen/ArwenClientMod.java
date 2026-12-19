package com.arwen;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class ArwenClientMod implements ClientModInitializer {
	private static KeyBinding menuKey;

	@Override
	public void onInitializeClient() {
		menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.arwen-client.menu",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_RIGHT_SHIFT,
				"category.arwen-client"
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (menuKey.wasPressed()) {
				if (client.player != null && client.currentScreen == null) {
					client.setScreen(new ArwenMenuScreen());
				}
			}
		});
	}

	private static final class ArwenMenuScreen extends Screen {
		private ArwenMenuScreen() {
			super(Text.literal("ArwenClient"));
		}

		@Override
		protected void init() {
			int w = 160;
			int x = (this.width - w) / 2;
			int y = this.height / 2 - 10;

			this.addDrawableChild(ButtonWidget.builder(
					Text.literal("Kapat"),
					btn -> MinecraftClient.getInstance().setScreen(null)
			).dimensions(x, y, w, 20).build());
		}

		@Override
		public void render(DrawContext context, int mouseX, int mouseY, float delta) {
			this.renderBackground(context, mouseX, mouseY, delta);
			context.drawCenteredTextWithShadow(
					this.textRenderer,
					this.title,
					this.width / 2,
					this.height / 2 - 38,
					0xFFFFFF
			);
			super.render(context, mouseX, mouseY, delta);
		}

		@Override
		public boolean shouldPause() {
			return false;
		}
	}
}
