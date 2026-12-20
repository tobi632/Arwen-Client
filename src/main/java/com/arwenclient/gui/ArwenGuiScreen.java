package com.arwenclient.gui;

import com.arwenclient.config.ArwenConfig;
import com.arwenclient.module.render.FpsOptimizer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class ArwenGuiScreen extends Screen {
    private final Screen parent;

    public ArwenGuiScreen(Screen parent) {
        super(Text.translatable("screen.arwenclient.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ArwenConfig cfg = ArwenConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean tr = "tr".equalsIgnoreCase(cfg.language);

        int centerX = this.width / 2 - 100;
        int y = this.height / 5;

        addDrawableChild(ButtonWidget.builder(
                Text.literal((tr ? "Dil / Language: " : "Language / Dil: ") + (tr ? "TR" : "EN")),
                btn -> {
                    cfg.language = tr ? "en" : "tr";
                    cfg.save();
                    applyMinecraftLocale(mc, cfg.language);
                    this.clearAndInit();
                }).dimensions(centerX, y, 200, 20).build());

        y += 24;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(label(tr, "Elytra Hedef", "Elytra Target", cfg.elytraTargetEnabled)),
                btn -> {
                    cfg.elytraTargetEnabled = !cfg.elytraTargetEnabled;
                    cfg.save();
                    this.clearAndInit();
                }).dimensions(centerX, y, 200, 20).build());

        y += 24;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(label(tr, "Oto Rotasyon", "Auto Rotation", cfg.elytraApplyRotation)),
                btn -> {
                    cfg.elytraApplyRotation = !cfg.elytraApplyRotation;
                    cfg.save();
                    this.clearAndInit();
                }).dimensions(centerX, y, 200, 20).build());

        y += 24;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(label(tr, "FPS Optimizasyonu", "FPS Optimizer", cfg.fpsOptimizerEnabled)),
                btn -> {
                    cfg.fpsOptimizerEnabled = !cfg.fpsOptimizerEnabled;
                    cfg.save();
                    FpsOptimizer.apply(mc);
                    this.clearAndInit();
                }).dimensions(centerX, y, 200, 20).build());

        y += 24;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(label(tr, "Bulutları Kapat", "Disable Clouds", cfg.disableClouds)),
                btn -> {
                    cfg.disableClouds = !cfg.disableClouds;
                    cfg.save();
                    FpsOptimizer.apply(mc);
                    this.clearAndInit();
                }).dimensions(centerX, y, 200, 20).build());

        y += 24;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(label(tr, "Gölgeleri Kapat", "Disable Shadows", cfg.disableEntityShadows)),
                btn -> {
                    cfg.disableEntityShadows = !cfg.disableEntityShadows;
                    cfg.save();
                    FpsOptimizer.apply(mc);
                    this.clearAndInit();
                }).dimensions(centerX, y, 200, 20).build());

        y += 24;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(label(tr, "Yumuşak Işık (AO) Kapat", "Disable AO", cfg.disableAo)),
                btn -> {
                    cfg.disableAo = !cfg.disableAo;
                    cfg.save();
                    FpsOptimizer.apply(mc);
                    this.clearAndInit();
                }).dimensions(centerX, y, 200, 20).build());

        y += 24;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(tr ? "Geri" : "Back"),
                btn -> this.close()
        ).dimensions(centerX, y, 200, 20).build());
    }

    private static String label(boolean tr, String trText, String enText, boolean state) {
        String name = tr ? trText : enText;
        String val = tr ? (state ? "AÇIK" : "KAPALI") : (state ? "ON" : "OFF");
        return name + ": " + val;
    }

    private static void applyMinecraftLocale(MinecraftClient mc, String lang) {
        if (mc == null || mc.getLanguageManager() == null) return;
        try {
            mc.getLanguageManager().setLanguage("tr".equalsIgnoreCase(lang) ? "tr_tr" : "en_us");
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(this.parent);
    }
}
