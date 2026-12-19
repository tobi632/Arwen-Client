package com.arwen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ArwenClientMod implements ClientModInitializer {
	public static final double MIN_HITBOX = 0.0;
	public static final double MAX_HITBOX = 10.0;

	private static KeyBinding menuKey;
	public static boolean fullbrightEnabled = false;
	public static boolean chestEspEnabled = false;
	public static boolean playerEspEnabled = false;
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

		WorldRenderEvents.AFTER_ENTITIES.register(this::renderThroughWalls);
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

	public static Box getExpandedHitbox(Entity entity, Box original) {
		if (!hitboxEnabled || hitboxSize <= 0.0 || entity == null || !(entity instanceof LivingEntity)) {
			return original;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player != null && entity == client.player) {
			return original;
		}
		double xz = hitboxSize * 0.5;
		double y = Math.min(hitboxSize * 0.25, 1.5);
		return original.expand(xz, y, xz);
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

	private void renderThroughWalls(WorldRenderContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientWorld world = client.world;
		if (world == null || client.player == null || context.matrixStack() == null) {
			return;
		}

		List<Box> chestBoxes = new ArrayList<>();
		if (chestEspEnabled) {
			int radius = 5;
			ChunkPos center = client.player.getChunkPos();
			for (int cx = center.x - radius; cx <= center.x + radius; cx++) {
				for (int cz = center.z - radius; cz <= center.z + radius; cz++) {
					WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz, false);
					if (chunk == null) {
						continue;
					}
					for (BlockEntity be : chunk.getBlockEntities().values()) {
						if (be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity) {
							BlockPos pos = be.getPos();
							chestBoxes.add(new Box(
									pos.getX() + 0.06, pos.getY(), pos.getZ() + 0.06,
									pos.getX() + 0.94, pos.getY() + 0.88, pos.getZ() + 0.94
							));
						}
					}
				}
			}
		}

		List<Box> playerBoxes = new ArrayList<>();
		List<Box> hitBoxes = new ArrayList<>();
		for (Entity entity : world.getEntities()) {
			if (entity == client.player) {
				continue;
			}
			if (entity.squaredDistanceTo(client.player) > 128.0 * 128.0) {
				continue;
			}
			if (playerEspEnabled && entity instanceof PlayerEntity) {
				playerBoxes.add(entity.getBoundingBox());
			}
			if (hitboxEnabled && hitboxSize > 0.0 && entity instanceof LivingEntity) {
				hitBoxes.add(getExpandedHitbox(entity, entity.getBoundingBox()));
			}
		}

		if (chestBoxes.isEmpty() && playerBoxes.isEmpty() && hitBoxes.isEmpty()) {
			return;
		}

		Vec3d cam = context.camera().getPos();
		var matrices = context.matrixStack();
		matrices.push();
		matrices.translate(-cam.x, -cam.y, -cam.z);
		Matrix4f matrix = matrices.peek().getPositionMatrix();

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		RenderSystem.lineWidth(2.0f);
		RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

		for (Box box : chestBoxes) {
			addBoxLines(buffer, matrix, box, 1.0f, 0.85f, 0.1f, 0.95f);
		}
		for (Box box : playerBoxes) {
			addBoxLines(buffer, matrix, box, 1.0f, 0.22f, 0.32f, 0.95f);
		}
		for (Box box : hitBoxes) {
			addBoxLines(buffer, matrix, box, 0.2f, 0.95f, 0.45f, 0.90f);
		}

		BufferRenderer.drawWithGlobalProgram(buffer.end());

		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
		matrices.pop();
	}

	private static void addBoxLines(BufferBuilder buffer, Matrix4f m, Box b, float r, float g, float bCol, float a) {
		float x1 = (float) b.minX, y1 = (float) b.minY, z1 = (float) b.minZ;
		float x2 = (float) b.maxX, y2 = (float) b.maxY, z2 = (float) b.maxZ;

		line(buffer, m, x1, y1, z1, x2, y1, z1, r, g, bCol, a);
		line(buffer, m, x2, y1, z1, x2, y1, z2, r, g, bCol, a);
		line(buffer, m, x2, y1, z2, x1, y1, z2, r, g, bCol, a);
		line(buffer, m, x1, y1, z2, x1, y1, z1, r, g, bCol, a);

		line(buffer, m, x1, y2, z1, x2, y2, z1, r, g, bCol, a);
		line(buffer, m, x2, y2, z1, x2, y2, z2, r, g, bCol, a);
		line(buffer, m, x2, y2, z2, x1, y2, z2, r, g, bCol, a);
		line(buffer, m, x1, y2, z2, x1, y2, z1, r, g, bCol, a);

		line(buffer, m, x1, y1, z1, x1, y2, z1, r, g, bCol, a);
		line(buffer, m, x2, y1, z1, x2, y2, z1, r, g, bCol, a);
		line(buffer, m, x2, y1, z2, x2, y2, z2, r, g, bCol, a);
		line(buffer, m, x1, y1, z2, x1, y2, z2, r, g, bCol, a);
	}

	private static void line(BufferBuilder buffer, Matrix4f m,
							 float x1, float y1, float z1,
							 float x2, float y2, float z2,
							 float r, float g, float b, float a) {
		buffer.vertex(m, x1, y1, z1).color(r, g, b, a);
		buffer.vertex(m, x2, y2, z2).color(r, g, b, a);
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
			int gap = 6;
			int btnW = Math.min(105, (this.width - 36 - gap * 3) / 4);
			int totalW = btnW * 4 + gap * 3;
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
					getChestEspLabel(),
					btn -> {
						chestEspEnabled = !chestEspEnabled;
						btn.setMessage(getChestEspLabel());
					}
			).dimensions(startX + (btnW + gap), y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(
					getPlayerEspLabel(),
					btn -> {
						playerEspEnabled = !playerEspEnabled;
						btn.setMessage(getPlayerEspLabel());
					}
			).dimensions(startX + (btnW + gap) * 2, y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(
					getHitboxToggleLabel(),
					btn -> {
						hitboxEnabled = !hitboxEnabled;
						btn.setMessage(getHitboxToggleLabel());
					}
			).dimensions(startX + (btnW + gap) * 3, y, btnW, 24).build());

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

		private static Text getChestEspLabel() {
			return Text.literal("Sandık ESP: " + (chestEspEnabled ? "Açık" : "Kapalı"));
		}

		private static Text getPlayerEspLabel() {
			return Text.literal("İnsan ESP: " + (playerEspEnabled ? "Açık" : "Kapalı"));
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
