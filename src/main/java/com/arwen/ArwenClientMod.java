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
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public class ArwenClientMod implements ClientModInitializer {
	public static final double MIN_HITBOX = 0.0;
	public static final double MAX_HITBOX = 10.0;

	private static KeyBinding menuKey;
	public static boolean fullbrightEnabled = false;
	public static boolean hitboxEnabled = false;
	public static double hitboxSize = 1.00;
	private static Double previousGamma = null;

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
			applyFullbright(client);
		});
	}

	public static void setHitboxSize(double value) {
		hitboxSize = Math.max(MIN_HITBOX, Math.min(MAX_HITBOX, Math.round(value * 100.0) / 100.0));
	}

	public static void cycleHitboxSize() {
		double next = hitboxSize + 1.0;
		if (next > MAX_HITBOX + 1e-9) {
			next = MIN_HITBOX;
		}
		setHitboxSize(next);
	}

	private static void applyFullbright(MinecraftClient client) {
		if (client.options == null) {
			return;
		}
		var gammaOption = client.options.getGamma();
		if (fullbrightEnabled) {
			if (previousGamma == null) {
				previousGamma = gammaOption.getValue();
			}
			if (gammaOption.getValue() < 1.0) {
				gammaOption.setValue(1.0);
			}
			if (client.player != null && client.world != null && client.world.isClient()) {
				StatusEffectInstance current = client.player.getStatusEffect(StatusEffects.NIGHT_VISION);
				if (current == null || current.getDuration() < 260) {
					client.player.addStatusEffect(new StatusEffectInstance(
							StatusEffects.NIGHT_VISION, 420, 0, true, false, false
					));
				}
			}
		} else if (previousGamma != null) {
			gammaOption.setValue(previousGamma);
			previousGamma = null;
			if (client.player != null) {
				StatusEffectInstance current = client.player.getStatusEffect(StatusEffects.NIGHT_VISION);
				if (current != null && current.isAmbient() && !current.shouldShowParticles()) {
					client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
				}
			}
		}
	}

	private static final class ArwenMenuScreen extends Screen {
		private int bgTicks = 0;
		private int sliderX;
		private int sliderY;
		private int sliderW;
		private int sliderH = 20;
		private boolean draggingHitbox = false;
		private ButtonWidget hitboxValueButton;

		private ArwenMenuScreen() {
			super(Text.literal("ArwenClient Menü"));
		}

		@Override
		protected void init() {
			int gap = 8;
			int btnW = Math.min(140, (this.width - 40 - gap) / 2);
			int totalW = btnW * 2 + gap;
			int startX = (this.width - totalW) / 2;
			int y = this.height / 2 - 26;

			this.addDrawableChild(ButtonWidget.builder(
					getFullbrightLabel(),
					btn -> {
						fullbrightEnabled = !fullbrightEnabled;
						btn.setMessage(getFullbrightLabel());
					}
			).dimensions(startX, y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(
					getHitboxToggleLabel(),
					btn -> {
						hitboxEnabled = !hitboxEnabled;
						btn.setMessage(getHitboxToggleLabel());
					}
			).dimensions(startX + btnW + gap, y, btnW, 24).build());

			sliderW = Math.min(260, this.width - 80);
			sliderX = (this.width - sliderW) / 2;
			sliderY = y + 34;

			hitboxValueButton = this.addDrawableChild(ButtonWidget.builder(
					getHitboxValueLabel(),
					btn -> {
						cycleHitboxSize();
						btn.setMessage(getHitboxValueLabel());
					}
			).dimensions(sliderX, sliderY + 26, sliderW, 20).build());

			this.addDrawableChild(ButtonWidget.builder(
					Text.literal("Kapat"),
					btn -> MinecraftClient.getInstance().setScreen(null)
			).dimensions((this.width - 140) / 2, sliderY + 54, 140, 22).build());
		}

		private void updateHitboxFromMouse(double mouseX) {
			double ratio = (mouseX - sliderX) / (double) sliderW;
			setHitboxSize(ratio * MAX_HITBOX);
			if (hitboxValueButton != null) {
				hitboxValueButton.setMessage(getHitboxValueLabel());
			}
		}

		@Override
		public boolean mouseClicked(double mouseX, double mouseY, int button) {
			if (button == 0 && mouseX >= sliderX && mouseX <= sliderX + sliderW
					&& mouseY >= sliderY && mouseY <= sliderY + sliderH) {
				draggingHitbox = true;
				updateHitboxFromMouse(mouseX);
				return true;
			}
			return super.mouseClicked(mouseX, mouseY, button);
		}

		@Override
		public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
			if (button == 0 && draggingHitbox) {
				updateHitboxFromMouse(mouseX);
				return true;
			}
			return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
		}

		@Override
		public boolean mouseReleased(double mouseX, double mouseY, int button) {
			if (button == 0 && draggingHitbox) {
				draggingHitbox = false;
				return true;
			}
			return super.mouseReleased(mouseX, mouseY, button);
		}

		private static Text getFullbrightLabel() {
			return Text.literal("Fullbright: " + (fullbrightEnabled ? "Açık" : "Kapalı"));
		}

		private static Text getHitboxToggleLabel() {
			return Text.literal("Hitbox: " + (hitboxEnabled ? "Açık" : "Kapalı"));
		}

		private static Text getHitboxValueLabel() {
			return Text.literal(String.format(Locale.US, "Hitbox Sınır: %.2f / 10.00 (Tıkla)", hitboxSize));
		}

		@Override
		public void tick() {
			super.tick();
			bgTicks++;
		}

		@Override
		public void render(DrawContext context, int mouseX, int mouseY, float delta) {
			VideoBackground.render(context, this.width, this.height, bgTicks);
			context.drawCenteredTextWithShadow(
					this.textRenderer,
					this.title,
					this.width / 2,
					this.height / 2 - 54,
					0xFFFFFF
			);

			context.fill(sliderX, sliderY, sliderX + sliderW, sliderY + sliderH, 0xCC1E2430);
			int fillW = (int) Math.round((hitboxSize / MAX_HITBOX) * sliderW);
			context.fill(sliderX, sliderY, sliderX + fillW, sliderY + sliderH, 0xFF34C759);
			context.drawCenteredTextWithShadow(
					this.textRenderer,
					Text.literal(String.format(Locale.US, "Sınır: %.2f", hitboxSize)),
					sliderX + sliderW / 2,
					sliderY + 6,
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
