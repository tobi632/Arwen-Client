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
	public enum Language { TR, EN }

	public static final double MIN_HITBOX = 0.0, MAX_HITBOX = 10.0, DEFAULT_HITBOX = 1.00;
	public static final int MAX_ESP_CHUNKS = 32;
	public static final double MAX_ESP_DIST = MAX_ESP_CHUNKS * 16.0;

	private static KeyBinding menuKey;
	public static Language language = Language.TR;
	public static boolean fullbrightEnabled = false, chestEspEnabled = true, playerEspEnabled = true;
	public static boolean hitboxEnabled = false, minimapEnabled = true, flyEnabled = false, fastBreakEnabled = true;
	public static double hitboxSize = DEFAULT_HITBOX;

	private static Double previousGamma = null;
	private static int flyTicks = 0, mapTicks = 0, lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
	private static final int MAP_SIZE = 72, MAP_R = MAP_SIZE / 2;
	private static final int[] mapColors = new int[MAP_SIZE * MAP_SIZE];

	@Override
	public void onInitializeClient() {
		menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.arwen-client.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.arwen-client"));

		ClientTickEvents.END_CLIENT_TICK.register(c -> {
			while (menuKey.wasPressed()) {
				if (c.player != null && c.currentScreen == null) c.setScreen(new ArwenMenuScreen());
			}
			applyFullbright(c); applyFly(c); applyFastBreak(c); updateMap(c);
		});

		AttackBlockCallback.EVENT.register((p, w, h, pos, dir) -> {
			if (w.isClient() && fastBreakEnabled && p != null) {
				BlockState s = w.getBlockState(pos);
				MinecraftClient c = MinecraftClient.getInstance();
				if (!s.isAir() && s.getHardness(w, pos) >= 0 && c.interactionManager != null) {
					c.interactionManager.updateBlockBreakingProgress(pos, dir);
				}
			}
			return ActionResult.PASS;
		});

		WorldRenderEvents.AFTER_ENTITIES.register(this::renderThroughWalls);
		HudRenderCallback.EVENT.register((ctx, tc) -> renderMap(ctx));
	}

	public static String tr(String tr, String en) { return language == Language.EN ? en : tr; }

	public static void setHitboxSize(double v) {
		hitboxSize = Math.round(Math.max(MIN_HITBOX, Math.min(MAX_HITBOX, v)) * 100.0) / 100.0;
	}

	public static void cycleHitboxSize() {
		double n = hitboxSize + 1.0;
		setHitboxSize(n > MAX_HITBOX + 1e-9 ? MIN_HITBOX : n);
	}

	public static double getEffectiveHitboxSize() {
		return Math.max(DEFAULT_HITBOX, hitboxSize);
	}

	public static Box getExpandedHitbox(Entity e, Box orig) {
		if (!hitboxEnabled || !(e instanceof LivingEntity)) return orig;
		MinecraftClient c = MinecraftClient.getInstance();
		if (c.player != null && e == c.player) return orig;
		double s = getEffectiveHitboxSize();
		return orig.expand(s * 0.5, Math.min(s * 0.25, 1.5), s * 0.5);
	}

	private static void applyFullbright(MinecraftClient c) {
		if (c.options == null) return;
		var g = c.options.getGamma();
		if (fullbrightEnabled) {
			if (previousGamma == null) previousGamma = g.getValue();
			if (g.getValue() < 1.0) g.setValue(1.0);
			if (c.player != null && c.world != null && c.world.isClient()) {
				var cur = c.player.getStatusEffect(StatusEffects.NIGHT_VISION);
				if (cur == null || cur.getDuration() < 260) {
					c.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 420, 0, true, false, false));
				}
			}
		} else if (previousGamma != null) {
			g.setValue(previousGamma); previousGamma = null;
			if (c.player != null) {
				var cur = c.player.getStatusEffect(StatusEffects.NIGHT_VISION);
				if (cur != null && cur.isAmbient() && !cur.shouldShowParticles()) c.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
			}
		}
	}

	private static void applyFly(MinecraftClient c) {
		if (c.player == null || c.world == null) { flyTicks = 0; return; }
		var ab = c.player.getAbilities();
		if (flyEnabled) {
			ab.allowFlying = true; ab.flying = true;
			if (++flyTicks >= 20 && !c.player.isOnGround()) {
				Vec3d v = c.player.getVelocity(); c.player.setVelocity(v.x, -0.04, v.z); flyTicks = 0;
			}
		} else if (ab.allowFlying) {
			ab.flying = false; ab.allowFlying = c.player.isCreative() || c.player.isSpectator(); flyTicks = 0;
		}
	}

	private static void applyFastBreak(MinecraftClient c) {
		if (!fastBreakEnabled || c.interactionManager == null || c.player == null || c.world == null) return;
		if (c.options.attackKey.isPressed() && c.crosshairTarget != null
				&& c.crosshairTarget.getType() == HitResult.Type.BLOCK) {
			BlockHitResult hit = (BlockHitResult) c.crosshairTarget;
			BlockPos p = hit.getBlockPos(); BlockState s = c.world.getBlockState(p);
			if (!s.isAir() && s.getHardness(c.world, p) >= 0) {
				c.interactionManager.updateBlockBreakingProgress(p, hit.getSide());
				c.interactionManager.updateBlockBreakingProgress(p, hit.getSide());
			}
		}
	}

	private static boolean isContainer(BlockEntity be) {
		return be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity || be instanceof BarrelBlockEntity;
	}

	private static void updateMap(MinecraftClient c) {
		if (!minimapEnabled || c.world == null || c.player == null) return;
		int px = c.player.getBlockX(), pz = c.player.getBlockZ();
		if (++mapTicks % 3 != 0 && px == lastX && pz == lastZ) return;
		lastX = px; lastZ = pz;
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int dz = -MAP_R; dz < MAP_R; dz++) for (int dx = -MAP_R; dx < MAP_R; dx++) {
			int idx = (dz + MAP_R) * MAP_SIZE + (dx + MAP_R), wx = px + dx, wz = pz + dz;
			var ch = c.world.getChunk(ChunkSectionPos.getSectionCoord(wx), ChunkSectionPos.getSectionCoord(wz), ChunkStatus.FULL, false);
			if (ch == null) { mapColors[idx] = 0; continue; }
			int y = ch.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, wx & 15, wz & 15);
			pos.set(wx, Math.max(c.world.getBottomY(), y - 1), wz);
			int col = c.world.getBlockState(pos).getMapColor(c.world, pos).color;
			mapColors[idx] = col == 0 ? 0 : (0xFF000000 | col);
		}
	}

	private void renderMap(DrawContext ctx) {
		MinecraftClient c = MinecraftClient.getInstance();
		if (!minimapEnabled || c.world == null || c.player == null || c.options.hudHidden) return;
		int x0 = 8, y0 = 8;
		ctx.fill(x0 - 2, y0 - 2, x0 + MAP_SIZE + 2, y0 + MAP_SIZE + 2, 0xCC0B0E14);
		for (int r = 0; r < MAP_SIZE; r++) for (int col = 0; col < MAP_SIZE; col++) {
			int argb = mapColors[r * MAP_SIZE + col];
			if (argb != 0) ctx.fill(x0 + col, y0 + r, x0 + col + 1, y0 + r + 1, argb);
		}
		int cx = x0 + MAP_R, cz = y0 + MAP_R;
		if (chestEspEnabled) {
			ChunkPos cp = c.player.getChunkPos();
			for (int x = cp.x - 6; x <= cp.x + 6; x++) for (int z = cp.z - 6; z <= cp.z + 6; z++) {
				WorldChunk ch = c.world.getChunkManager().getWorldChunk(x, z, false);
				if (ch == null) continue;
				for (BlockEntity be : ch.getBlockEntities().values()) if (isContainer(be)) {
					int dx = be.getPos().getX() - c.player.getBlockX(), dz = be.getPos().getZ() - c.player.getBlockZ();
					if (Math.abs(dx) < MAP_R && Math.abs(dz) < MAP_R) ctx.fill(cx + dx - 1, cz + dz - 1, cx + dx + 1, cz + dz + 1, 0xFFFFD60A);
				}
			}
		}
		for (PlayerEntity p : c.world.getPlayers()) if (p != c.player) {
			int dx = (int) Math.round(p.getX() - c.player.getX()), dz = (int) Math.round(p.getZ() - c.player.getZ());
			if (Math.abs(dx) < MAP_R && Math.abs(dz) < MAP_R) ctx.fill(cx + dx - 1, cz + dz - 1, cx + dx + 2, cz + dz + 2, 0xFFFF3B4A);
		}
		ctx.fill(cx - 2, cz - 2, cx + 2, cz + 2, 0xFFFFFFFF);
	}

	private void renderThroughWalls(WorldRenderContext ctx) {
		MinecraftClient c = MinecraftClient.getInstance();
		ClientWorld w = c.world;
		if (w == null || c.player == null || ctx.matrixStack() == null) return;
		double maxSq = MAX_ESP_DIST * MAX_ESP_DIST;
		List<Box> chests = new ArrayList<>(), players = new ArrayList<>(), hits = new ArrayList<>();
		if (chestEspEnabled) {
			ChunkPos cp = c.player.getChunkPos();
			for (int x = cp.x - MAX_ESP_CHUNKS; x <= cp.x + MAX_ESP_CHUNKS; x++) {
				for (int z = cp.z - MAX_ESP_CHUNKS; z <= cp.z + MAX_ESP_CHUNKS; z++) {
					WorldChunk ch = w.getChunkManager().getWorldChunk(x, z, false);
					if (ch == null) continue;
					for (BlockEntity be : ch.getBlockEntities().values()) if (isContainer(be)) {
						BlockPos p = be.getPos();
						if (p.getSquaredDistance(c.player.getBlockPos()) <= maxSq) {
							chests.add(new Box(p.getX() + 0.05, p.getY(), p.getZ() + 0.05, p.getX() + 0.95, p.getY() + 0.9, p.getZ() + 0.95));
						}
					}
				}
			}
		}
		for (Entity e : w.getEntities()) if (e != c.player && e.squaredDistanceTo(c.player) <= maxSq) {
			Box b = e.getBoundingBox();
			if (playerEspEnabled && e instanceof PlayerEntity) players.add(b);
			if (hitboxEnabled && e instanceof LivingEntity) hits.add(getExpandedHitbox(e, b));
		}
		if (chests.isEmpty() && players.isEmpty() && hits.isEmpty()) return;

		Vec3d cam = ctx.camera().getPos();
		var ms = ctx.matrixStack();
		ms.push(); ms.translate(-cam.x, -cam.y, -cam.z);
		Matrix4f m = ms.peek().getPositionMatrix();

		RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.disableCull();
		RenderSystem.lineWidth(2.6f); RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

		BufferBuilder buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
		for (Box b : chests) addBox(buf, m, b, 1f, .85f, .08f, 1f);
		for (Box b : players) addBox(buf, m, b, 1f, .2f, .3f, 1f);
		for (Box b : hits) addBox(buf, m, b, .15f, .95f, .45f, .95f);
		BufferRenderer.drawWithGlobalProgram(buf.end());

		RenderSystem.depthMask(true); RenderSystem.enableCull(); RenderSystem.enableDepthTest(); RenderSystem.disableBlend();
		ms.pop();
	}

	private static void addBox(BufferBuilder buf, Matrix4f m, Box b, float r, float g, float bl, float a) {
		float x1 = (float) b.minX, y1 = (float) b.minY, z1 = (float) b.minZ, x2 = (float) b.maxX, y2 = (float) b.maxY, z2 = (float) b.maxZ;
		line(buf, m, x1, y1, z1, x2, y1, z1, r, g, bl, a); line(buf, m, x2, y1, z1, x2, y1, z2, r, g, bl, a);
		line(buf, m, x2, y1, z2, x1, y1, z2, r, g, bl, a); line(buf, m, x1, y1, z2, x1, y1, z1, r, g, bl, a);
		line(buf, m, x1, y2, z1, x2, y2, z1, r, g, bl, a); line(buf, m, x2, y2, z1, x2, y2, z2, r, g, bl, a);
		line(buf, m, x2, y2, z2, x1, y2, z2, r, g, bl, a); line(buf, m, x1, y2, z2, x1, y2, z1, r, g, bl, a);
		line(buf, m, x1, y1, z1, x1, y2, z1, r, g, bl, a); line(buf, m, x2, y1, z1, x2, y2, z1, r, g, bl, a);
		line(buf, m, x2, y1, z2, x2, y2, z2, r, g, bl, a); line(buf, m, x1, y1, z2, x1, y2, z2, r, g, bl, a);
	}

	private static void line(BufferBuilder buf, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, float r, float g, float bl, float a) {
		buf.vertex(m, x1, y1, z1).color(r, g, bl, a); buf.vertex(m, x2, y2, z2).color(r, g, bl, a);
	}

	private static final class ArwenMenuScreen extends Screen {
		private int bgTicks = 0, sx, sy, sw, sh = 20;
		private boolean dragging = false;
		private ButtonWidget hbBtn;

		private ArwenMenuScreen() { super(Text.literal(tr("ArwenClient Menü", "ArwenClient Menu"))); }

		@Override
		protected void init() {
			clearChildren();
			addDrawableChild(ButtonWidget.builder(Text.literal(tr("Ayarlar", "Settings")),
					b -> MinecraftClient.getInstance().setScreen(new ArwenSettingsScreen())).dimensions(width - 114, 10, 104, 22).build());

			final String[][] defs = {
				{ "Tam Parlaklık", "Fullbright" },
				{ "Sandık Görünümü", "Chest ESP" },
				{ "Oyuncu Görünümü", "Player ESP" },
				{ "Vuruş Kutusu", "Hitbox" },
				{ "Harita", "Minimap" },
				{ "Uçuş", "Fly" },
				{ "Hızlı Kırma", "Fast Break" }
			};
			int gap = 4, btnW = Math.min(108, (width - 24 - gap * 6) / 7), startX = (width - (btnW * 7 + gap * 6)) / 2, y = height / 2 - 28;
			for (int i = 0; i < defs.length; i++) {
				final int idx = i;
				final String trLabel = defs[i][0];
				final String enLabel = defs[i][1];
				addDrawableChild(ButtonWidget.builder(label(trLabel, enLabel, toggleState(idx)), b -> {
					setToggle(idx, !toggleState(idx));
					b.setMessage(label(trLabel, enLabel, toggleState(idx)));
				}).dimensions(startX + (btnW + gap) * i, y, btnW, 24).build());
			}
			sw = Math.min(280, width - 80); sx = (width - sw) / 2; sy = y + 36;
			hbBtn = addDrawableChild(ButtonWidget.builder(hbLabel(), b -> { cycleHitboxSize(); b.setMessage(hbLabel()); }).dimensions(sx, sy + 26, sw, 20).build());
			addDrawableChild(ButtonWidget.builder(Text.literal(tr("Kapat", "Close")), b -> MinecraftClient.getInstance().setScreen(null)).dimensions((width - 140) / 2, sy + 54, 140, 22).build());
		}

		private static boolean toggleState(int i) {
			return switch (i) {
				case 0 -> fullbrightEnabled; case 1 -> chestEspEnabled; case 2 -> playerEspEnabled;
				case 3 -> hitboxEnabled; case 4 -> minimapEnabled; case 5 -> flyEnabled; default -> fastBreakEnabled;
			};
		}
		private static void setToggle(int i, boolean v) {
			switch (i) {
				case 0 -> fullbrightEnabled = v; case 1 -> chestEspEnabled = v; case 2 -> playerEspEnabled = v;
				case 3 -> hitboxEnabled = v; case 4 -> minimapEnabled = v; case 5 -> flyEnabled = v; default -> fastBreakEnabled = v;
			}
		}
		private static Text label(String t, String e, boolean on) {
			return Text.literal(tr(t, e) + ": " + (on ? tr("Açık", "On") : tr("Kapalı", "Off")));
		}
		private static Text hbLabel() {
			return Text.literal(String.format(Locale.US, tr("Vuruş Kutusu Sınırı: %.2f / 10.00", "Hitbox Limit: %.2f / 10.00"), hitboxSize));
		}

		private void updateSlider(double mx) {
			setHitboxSize(((mx - sx) / sw) * MAX_HITBOX);
			if (hbBtn != null) hbBtn.setMessage(hbLabel());
		}
		@Override public boolean mouseClicked(double mx, double my, int btn) {
			if (btn == 0 && mx >= sx && mx <= sx + sw && my >= sy && my <= sy + sh) { dragging = true; updateSlider(mx); return true; }
			return super.mouseClicked(mx, my, btn);
		}
		@Override public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
			if (btn == 0 && dragging) { updateSlider(mx); return true; }
			return super.mouseDragged(mx, my, btn, dx, dy);
		}
		@Override public boolean mouseReleased(double mx, double my, int btn) {
			if (btn == 0 && dragging) { dragging = false; return true; }
			return super.mouseReleased(mx, my, btn);
		}
		@Override public void tick() { super.tick(); bgTicks++; }
		@Override public void render(DrawContext ctx, int mx, int my, float delta) {
			ctx.fill(0, 0, width, height, 0xCC0D111A);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(tr("ArwenClient Menü", "ArwenClient Menu")), width / 2, height / 2 - 58, 0xFFFFFF);
			ctx.fill(sx, sy, sx + sw, sy + sh, 0xCC1E2430);
			ctx.fill(sx, sy, sx + (int) Math.round((hitboxSize / MAX_HITBOX) * sw), sy + sh, 0xFF34C759);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(String.format(Locale.US, tr("Sınır: %.2f", "Limit: %.2f"), hitboxSize)), sx + sw / 2, sy + 6, 0xFFFFFF);
			super.render(ctx, mx, my, delta);
		}
		@Override public boolean shouldPause() { return false; }
	}

	private static final class ArwenSettingsScreen extends Screen {
		private ArwenSettingsScreen() { super(Text.literal(tr("Ayarlar", "Settings"))); }
		@Override protected void init() {
			clearChildren();
			int cx = (width - 220) / 2, y = height / 2 - 20;
			addDrawableChild(ButtonWidget.builder(Text.literal(tr("Dil: Türkçe", "Language: English")), b -> {
				language = language == Language.TR ? Language.EN : Language.TR; init();
			}).dimensions(cx, y, 220, 26).build());
			addDrawableChild(ButtonWidget.builder(Text.literal(tr("Geri", "Back")), b -> MinecraftClient.getInstance().setScreen(new ArwenMenuScreen())).dimensions(cx, y + 36, 220, 24).build());
		}
		@Override public void render(DrawContext ctx, int mx, int my, float delta) {
			ctx.fill(0, 0, width, height, 0xCC0D111A);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(tr("Ayarlar", "Settings")), width / 2, height / 2 - 54, 0xFFFFFF);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(tr("Görünüm Sınırı: 32 Chunk", "View Limit: 32 Chunks")), width / 2, height / 2 + 54, 0xD0D8E8);
			super.render(ctx, mx, my, delta);
		}
		@Override public boolean shouldPause() { return false; }
	}
}
