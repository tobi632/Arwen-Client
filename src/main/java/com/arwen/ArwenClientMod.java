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

public class ArwenClientMod implements ClientModInitializer {
	private static KeyBinding menuKey;
	private static boolean fullbrightEnabled = false;
	private static boolean chestEspEnabled = false;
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

		WorldRenderEvents.AFTER_ENTITIES.register(this::renderChestEsp);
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
			if (gammaOption.getValue() < 15.0) {
				gammaOption.setValue(15.0);
			}
		} else if (previousGamma != null) {
			gammaOption.setValue(previousGamma);
			previousGamma = null;
		}
	}

	private void renderChestEsp(WorldRenderContext context) {
		if (!chestEspEnabled) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		ClientWorld world = client.world;
		if (world == null || context.matrixStack() == null) {
			return;
		}

		List<Box> boxes = new ArrayList<>();
		int radius = 4;
		ChunkPos center = client.player != null ? client.player.getChunkPos() : new ChunkPos(0, 0);

		for (int cx = center.x - radius; cx <= center.x + radius; cx++) {
			for (int cz = center.z - radius; cz <= center.z + radius; cz++) {
				WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz, false);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity) {
						BlockPos pos = be.getPos();
						boxes.add(new Box(
								pos.getX() + 0.06, pos.getY(), pos.getZ() + 0.06,
								pos.getX() + 0.94, pos.getY() + 0.88, pos.getZ() + 0.94
						));
					}
				}
			}
		}

		if (boxes.isEmpty()) {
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
		RenderSystem.lineWidth(2.0f);
		RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

		for (Box box : boxes) {
			addBoxLines(buffer, matrix, box, 1.0f, 0.85f, 0.1f, 0.95f);
		}

		BufferRenderer.drawWithGlobalProgram(buffer.end());

		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
		matrices.pop();
	}

	private static void addBoxLines(BufferBuilder buffer, Matrix4f m, Box b, float r, float g, float bAlpha, float a) {
		float x1 = (float) b.minX, y1 = (float) b.minY, z1 = (float) b.minZ;
		float x2 = (float) b.maxX, y2 = (float) b.maxY, z2 = (float) b.maxZ;

		line(buffer, m, x1, y1, z1, x2, y1, z1, r, g, bAlpha, a);
		line(buffer, m, x2, y1, z1, x2, y1, z2, r, g, bAlpha, a);
		line(buffer, m, x2, y1, z2, x1, y1, z2, r, g, bAlpha, a);
		line(buffer, m, x1, y1, z2, x1, y1, z1, r, g, bAlpha, a);

		line(buffer, m, x1, y2, z1, x2, y2, z1, r, g, bAlpha, a);
		line(buffer, m, x2, y2, z1, x2, y2, z2, r, g, bAlpha, a);
		line(buffer, m, x2, y2, z2, x1, y2, z2, r, g, bAlpha, a);
		line(buffer, m, x1, y2, z2, x1, y2, z1, r, g, bAlpha, a);

		line(buffer, m, x1, y1, z1, x1, y2, z1, r, g, bAlpha, a);
		line(buffer, m, x2, y1, z1, x2, y2, z1, r, g, bAlpha, a);
		line(buffer, m, x2, y1, z2, x2, y2, z2, r, g, bAlpha, a);
		line(buffer, m, x1, y1, z2, x1, y2, z2, r, g, bAlpha, a);
	}

	private static void line(BufferBuilder buffer, Matrix4f m,
							 float x1, float y1, float z1,
							 float x2, float y2, float z2,
							 float r, float g, float b, float a) {
		buffer.vertex(m, x1, y1, z1).color(r, g, b, a);
		buffer.vertex(m, x2, y2, z2).color(r, g, b, a);
	}

	private static final class ArwenMenuScreen extends Screen {
		private ButtonWidget fullbrightButton;
		private ButtonWidget chestEspButton;

		private ArwenMenuScreen() {
			super(Text.literal("ArwenClient Menü"));
		}

		@Override
		protected void init() {
			int w = 180;
			int x = (this.width - w) / 2;
			int startY = this.height / 2 - 42;

			fullbrightButton = this.addDrawableChild(ButtonWidget.builder(
					getFullbrightLabel(),
					btn -> {
						fullbrightEnabled = !fullbrightEnabled;
						btn.setMessage(getFullbrightLabel());
					}
			).dimensions(x, startY, w, 22).build());

			chestEspButton = this.addDrawableChild(ButtonWidget.builder(
					getChestEspLabel(),
					btn -> {
						chestEspEnabled = !chestEspEnabled;
						btn.setMessage(getChestEspLabel());
					}
			).dimensions(x, startY + 28, w, 22).build());

			this.addDrawableChild(ButtonWidget.builder(
					Text.literal("Kapat"),
					btn -> MinecraftClient.getInstance().setScreen(null)
			).dimensions(x, startY + 64, w, 22).build());
		}

		private static Text getFullbrightLabel() {
			return Text.literal("Fullbright: " + (fullbrightEnabled ? "Açık" : "Kapalı"));
		}

		private static Text getChestEspLabel() {
			return Text.literal("Sandık ESP: " + (chestEspEnabled ? "Açık" : "Kapalı"));
		}

		@Override
		public void render(DrawContext context, int mouseX, int mouseY, float delta) {
			this.renderBackground(context, mouseX, mouseY, delta);
			context.drawCenteredTextWithShadow(
					this.textRenderer,
					this.title,
					this.width / 2,
					this.height / 2 - 72,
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


