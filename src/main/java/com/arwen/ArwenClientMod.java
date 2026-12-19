package com.arwen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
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
import net.minecraft.client.render.RenderTickCounter;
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
	public static final double MIN_HITBOX = 0.0;
	public static final double MAX_HITBOX = 10.0;
	public static final double DEFAULT_HITBOX = 1.00;

	private static KeyBinding menuKey;
	public static boolean fullbrightEnabled = false;
	public static boolean chestEspEnabled = false;
	public static boolean playerEspEnabled = false;
	public static boolean hitboxEnabled = false;
	public static boolean minimapEnabled = true;
	public static boolean flyEnabled = false;
	public static double hitboxSize = DEFAULT_HITBOX;

	private static Double previousGamma = null;
	private static int flyAntiKickTicks = 0;

	// Mini harita önbelleği (MojoLauncher FPS koruması için 3 tick'te bir yenilenir)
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
			updateMinimapCache(client);
		});

		WorldRenderEvents.AFTER_ENTITIES.register(this::renderThroughWalls);
		HudRenderCallback.EVENT.register(this::renderMinimapHud);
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

	public static double getEffectiveHitboxSize() {
		return Math.max(DEFAULT_HITBOX, hitboxSize);
	}

	public static Box getExpandedHitbox(Entity entity, Box original) {
		if (!hitboxEnabled || entity == null || !(entity instanceof LivingEntity)) {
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

	private void renderMinimapHud(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!minimapEnabled || client.world == null || client.player == null || client.options.hudHidden) {
			return;
		}

		int x0 = 8;
		int y0 = 8;
		context.fill(x0 - 2, y0 - 2, x0 + MAP_SIZE + 2, y0 + MAP_SIZE + 2, 0xCC
					 
