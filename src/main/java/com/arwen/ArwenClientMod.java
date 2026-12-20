package com.arwen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BarrelBlockEntity;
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
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ArwenClientMod implements ClientModInitializer {
	public enum Language {
		TR,
		EN
	}

	public static final double MIN_HITBOX = 0.0;
	public static final double MAX_HITBOX = 10.0;
	public static final double DEFAULT_HITBOX = 1.00;
	public static final int MAX_ESP_CHUNKS = 32;
	public static final double MAX_ESP_DISTANCE = MAX_ESP_CHUNKS * 16.0;

	private static KeyBinding menuKey;
	public static Language language = Language.TR;
	public static boolean fullbrightEnabled = false;
	public static boolean chestEspEnabled = true;
	public static boolean playerEspEnabled = true;
	public static boolean hitboxEnabled = false;
	public static boolean minimapEnabled = true;
	public static boolean flyEnabled = false;
	public static boolean fastBreakEnabled = true;
	public static double hitboxSize = DEFAULT_HITBOX;

	private static Double previousGamma = null;
	private static int flyAntiKickTicks = 0;

	private static final int MAP_SIZE = 72;
	private static final int MAP_RADIUS = MAP_SIZE / 2;
	private static final int[] cachedMapColors = new int[MAP_SIZE * MAP_SIZE];
	private static int lastMapCenterX = Integer.MIN_VALUE;
	private static int lastMapCenterZ = Integer.MIN_VALUE;
	private static int mapTickCounter = 0;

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
			applyFly(client);
			applyFastBreak(client);
			updateMinimapCache(client);
		});

		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (world.isClient() && fastBreakEnabled && player != null) {
				BlockState state = world.getBlockState(pos);
				if (!state.isAir() && state.getHardness(world, pos) >= 0) {
					MinecraftClient client = MinecraftClient.getInstance();
					if (client.interactionManager != null) {
						client.interactionManager.updateBlockBreakingProgress(pos, direction);
					}
				}
			}
			return ActionResult.PASS;
		});

		WorldRenderEvents.AFTER_ENTITIES.register(this::renderThroughWalls);
		HudRenderCallback.EVENT.register((context, tickCounter) -> renderMinimapHud(context));
	}

	public static String tr(String trText, String enText) {
		return language == Language.EN ? enText : trText;
	}

	public static void setHitboxSize(double value) {
		double clamped = Math.max(MIN_HITBOX, Math.min(MAX_HITBOX, value));
		hitboxSize = Math.round(clamped * 100.0) / 100.0;
	}

	public static void cycleHitboxSize() {
		double next = hitboxSize + 1.0;
		if (next > MAX_HITBOX + 1e-9) {
			next = MIN_HITBOX;
		}
		setHitboxSize(next);
	}

	public static double getEffectiveHitboxSize() {
		return Math.max(DEFAULT_HITBOX, hitboxSize);
	}

	public static Box getExpandedHitbox(Entity entity, Box original) {
		if (!hitboxEnabled || !(entity instanceof LivingEntity)) {
			return original;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player != null && entity == client.player) {
			return original;
		}
		double size = getEffectiveHitboxSize();
		double xz = size * 0.5;
		double y = Math.min(size * 0.25, 1.5);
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

	private static void applyFly(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			flyAntiKickTicks = 0;
			return;
		}
		var abilities = client.player.getAbilities();
		if (flyEnabled) {
			abilities.allowFlying = true;
			abilities.flying = true;
			flyAntiKickTicks++;
			if (flyAntiKickTicks >= 20 && !client.player.isOnGround()) {
				Vec3d vel = client.player.getVelocity();
				client.player.setVelocity(vel.x, -0.04, vel.z);
				flyAntiKickTicks = 0;
			}
		} else if (abilities.allowFlying) {
			boolean creativeOrSpectator = client.player.isCreative() || client.player.isSpectator();
			abilities.flying = false;
			abilities.allowFlying = creativeOrSpectator;
			flyAntiKickTicks = 0;
		}
	}

	private static void applyFastBreak(MinecraftClient client) {
		if (!fastBreakEnabled || client.interactionManager == null || client.player == null || client.world == null) {
			return;
		}
		if (client.options.attackKey.isPressed() && client.crosshairTarget != null
				&& client.crosshairTarget.getType() == HitResult.Type.BLOCK) {
			BlockHitResult blockHit = (BlockHitResult) client.crosshairTarget;
			BlockPos pos = blockHit.getBlockPos();
			BlockState state = client.world.getBlockState(pos);
			if (!state.isAir() && state.getHardness(client.world, pos) >= 0) {
				client.interactionManager.updateBlockBreakingProgress(pos, blockHit.getSide());
				client.interactionManager.updateBlockBreakingProgress(pos, blockHit.getSide());
			}
		}
	}

	private static boolean isTrackedContainer(BlockEntity be) {
		return be instanceof ChestBlockEntity
				|| be instanceof EnderChestBlockEntity
				|| be instanceof BarrelBlockEntity;
	}

	private static void updateMinimapCache(MinecraftClient client) {
		if (!minimapEnabled || client.world == null || client.player == null) {
			return;
		}
		mapTickCounter++;
		int px = client.player.getBlockX();
		int pz = client.player.getBlockZ();
		if (mapTickCounter % 3 != 0 && px == lastMapCenterX && pz == lastMapCenterZ) {
			return;
		}
		lastMapCenterX = px;
		lastMapCenterZ = pz;

		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int dz = -MAP_RADIUS; dz < MAP_RADIUS; dz++) {
			for (int dx = -MAP_RADIUS; dx < MAP_RADIUS; dx++) {
				int idx = (dz + MAP_RADIUS) * MAP_SIZE + (dx + MAP_RADIUS);
				int wx = px + dx;
				int wz = pz + dz;
				var chunk = client.world.getChunk(
						ChunkSectionPos.getSectionCoord(wx),
						ChunkSectionPos.getSectionCoord(wz),
						ChunkStatus.FULL,
						false
				);
				if (chunk == null) {
					cachedMapColors[idx] = 0;
					continue;
				}
				int topY = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, wx & 15, wz & 15);
				pos.set(wx, Math.max(client.world.getBottomY(), topY - 1), wz);
				int color = client.world.getBlockState(pos).getMapColor(client.world, pos).color;
				cachedMapColors[idx] = color == 0 ? 0 : (0xFF000000 | color);
			}
		}
	}

	private void renderMinimapHud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!minimapEnabled || client.world == null || client.player == null || client.options.hudHidden) {
			return;
		}

		int x0 = 8;
		int y0 = 8;
		context.fill(x0 - 2, y0 - 2, x0 + MAP_SIZE + 2, y0 + MAP_SIZE + 2, 0xCC0B0E14);

		for (int row = 0; row < MAP_SIZE; row++) {
			int y = y0 + row;
			int rowOffset = row * MAP_SIZE;
			for (int col = 0; col < MAP_SIZE; col++) {
				int argb = cachedMapColors[rowOffset + col];
				if (argb != 0) {
					context.fill(x0 + col, y, x0 + col + 1, y + 1, argb);
				}
			}
		}

		int cx = x0 + MAP_RADIUS;
		int cz = y0 + MAP_RADIUS;

		if (chestEspEnabled) {
			int chunkRadius = Math.min(MAX_ESP_CHUNKS, 6);
			ChunkPos center = client.player.getChunkPos();
			for (int cxChunk = center.x - chunkRadius; cxChunk <= center.x + chunkRadius; cxChunk++) {
				for (int czChunk = center.z - chunkRadius; czChunk <= center.z + chunkRadius; czChunk++) {
					WorldChunk chunk = client.world.getChunkManager().getWorldChunk(cxChunk, czChunk, false);
					if (chunk == null) {
						continue;
					}
					for (BlockEntity be : chunk.getBlockEntities().values()) {
						if (isTrackedContainer(be)) {
							int dx = be.getPos().getX() - client.player.getBlockX();
							int dz = be.getPos().getZ() - client.player.getBlockZ();
							if (Math.abs(dx) < MAP_RADIUS && Math.abs(dz) < MAP_RADIUS) {
								context.fill(cx + dx - 1, cz + dz - 1, cx + dx + 1, cz + dz + 1, 0xFFFFD60A);
							}
						}
					}
				}
			}
		}

		for (PlayerEntity other : client.world.getPlayers()) {
			if (other == client.player) {
				continue;
			}
			int dx = (int) Math.round(other.getX() - client.player.getX());
			int dz = (int) Math.round(other.getZ() - client.player.getZ());
			if (Math.abs(dx) < MAP_RADIUS && Math.abs(dz) < MAP_RADIUS) {
				context.fill(cx + dx - 1, cz + dz - 1, cx + dx + 2, cz + dz + 2, 0xFFFF3B4A);
			}
		}

		context.fill(cx - 2, cz - 2, cx + 2, cz + 2, 0xFFFFFFFF);
	}

	private void renderThroughWalls(WorldRenderContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientWorld world = client.world;
		if (world == null || client.player == null || context.matrixStack() == null) {
			return;
		}

		List<Box> chestBoxes = new ArrayList<>();
		if (chestEspEnabled) {
			ChunkPos center = client.player.getChunkPos();
			double maxDistSq = MAX_ESP_DISTANCE * MAX_ESP_DISTANCE;
			for (int cx = center.x - MAX_ESP_CHUNKS; cx <= center.x + MAX_ESP_CHUNKS; cx++) {
				for (int cz = center.z - MAX_ESP_CHUNKS; cz <= center.z + MAX_ESP_CHUNKS; cz++) {
					WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz, false);
					if (chunk == null) {
						continue;
					}
					for (BlockEntity be : chunk.getBlockEntities().values()) {
						if (!isTrackedContainer(be)) {
							continue;
						}
						BlockPos pos = be.getPos();
						if (pos.getSquaredDistance(client.player.getBlockPos()) > maxDistSq) {
							continue;
						}
						chestBoxes.add(new Box(
								pos.getX() + 0.05, pos.getY(), pos.getZ() + 0.05,
								pos.getX() + 0.95, pos.getY() + 0.90, pos.getZ() + 0.95
						));
					}
				}
			}
		}

		List<Box> playerBoxes = new ArrayList<>();
		List<Box> hitBoxes = new ArrayList<>();
		double maxEntityDistSq = MAX_ESP_DISTANCE * MAX_ESP_DISTANCE;
		for (Entity entity : world.getEntities()) {
			if (entity == client.player || entity.squaredDistanceTo(client.player) > maxEntityDistSq) {
				continue;
			}
			Box baseBox = entity.getBoundingBox();
			if (playerEspEnabled && entity instanceof PlayerEntity) {
				playerBoxes.add(baseBox);
			}
			if (hitboxEnabled && entity instanceof LivingEntity) {
				hitBoxes.add(getExpandedHitbox(entity, baseBox));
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
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
		RenderSystem.lineWidth(2.6f);
		RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

		for (Box box : chestBoxes) {
			addBoxLines(buffer, matrix, box, 1.0f, 0.85f, 0.08f, 1.0f);
		}
		for (Box box : playerBoxes) {
			addBoxLines(buffer, matrix, box, 1.0f, 0.20f, 0.30f, 1.0f);
		}
		for (Box box : hitBoxes) {
			addBoxLines(buffer, matrix, box, 0.15f, 0.95f, 0.45f, 0.95f);
		}

		BufferRenderer.drawWithGlobalProgram(buffer.end());

		RenderSystem.depthMask(true);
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
			super(Text.literal(tr("ArwenClient Menü", "ArwenClient Menu")));
		}

		@Override
		protected void init() {
			this.clearChildren();
			this.title = Text.literal(tr("ArwenClient Menü", "ArwenClient Menu"));

			int topBtnW = 104;
			this.addDrawableChild(ButtonWidget.builder(
					Text.literal(tr("Ayarlar", "Settings")),
					btn -> MinecraftClient.getInstance().setScreen(new ArwenSettingsScreen())
			).dimensions(this.width - topBtnW - 10, 10, topBtnW, 22).build());

			int count = 7;
			int gap = 4;
			int btnW = Math.min(108, (this.width - 24 - gap * (count - 1)) / count);
			int totalW = btnW * count + gap * (count - 1);
			int startX = (this.width - totalW) / 2;
			int y = this.height / 2 - 28;

			this.addDrawableChild(ButtonWidget.builder(getFullbrightLabel(), btn -> {
				fullbrightEnabled = !fullbrightEnabled;
				btn.setMessage(getFullbrightLabel());
			}).dimensions(startX, y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(getChestEspLabel(), btn -> {
				chestEspEnabled = !chestEspEnabled;
				btn.setMessage(getChestEspLabel());
			}).dimensions(startX + (btnW + gap), y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(getPlayerEspLabel(), btn -> {
				playerEspEnabled = !playerEspEnabled;
				btn.setMessage(getPlayerEspLabel());
			}).dimensions(startX + (btnW + gap) * 2, y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(getHitboxToggleLabel(), btn -> {
				hitboxEnabled = !hitboxEnabled;
				btn.setMessage(getHitboxToggleLabel());
			}).dimensions(startX + (btnW + gap) * 3, y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(getMinimapLabel(), btn -> {
				minimapEnabled = !minimapEnabled;
				btn.setMessage(getMinimapLabel());
			}).dimensions(startX + (btnW + gap) * 4, y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(getFlyLabel(), btn -> {
				flyEnabled = !flyEnabled;
				btn.setMessage(getFlyLabel());
			}).dimensions(startX + (btnW + gap) * 5, y, btnW, 24).build());

			this.addDrawableChild(ButtonWidget.builder(getFastBreakLabel(), btn -> {
				fastBreakEnabled = !fastBreakEnabled;
				btn.setMessage(getFastBreakLabel());
			}).dimensions(startX + (btnW + gap) * 6, y, btnW, 24).build());

			sliderW = Math.min(280, this.width - 80);
			sliderX = (this.width - sliderW) / 2;
			sliderY = y + 36;

			hitboxValueButton = this.addDrawableChild(ButtonWidget.builder(getHitboxValueLabel(), btn -> {
				cycleHitboxSize();
				btn.setMessage(getHitboxValueLabel());
			}).dimensions(sliderX, sliderY + 26, sliderW, 20).build());

			this.addDrawableChild(ButtonWidget.builder(
					Text.literal(tr("Kapat", "Close")),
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
		public boolean shouldPause() {
			return false;
		}
	}
}