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
			if (client.player
