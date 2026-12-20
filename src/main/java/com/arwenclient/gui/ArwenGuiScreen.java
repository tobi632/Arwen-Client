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
        super(Text.literal("ArwenClient"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ArwenConfig cfg = ArwenConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        int centerX = this.width / 2 - 100;
        int y = this.height / 4;

        addDrawableChild(ButtonWidget.builder(
                Text.literal("ElytraTarget: " + (cfg.elytraTargetEnabled ? "ACIK" : "KAPALI")),
                btn -> {
                    cfg.elytraTargetEnabled = !cfg.elytraTargetEnabled;
                    btn.setMessage(Text.literal("ElytraTarget: " + (cfg.elytraTargetEnabled ? "ACIK" : "KAPALI")));
                    cfg.save();
                }).dimensions(centerX, y, 200, 20).build());

        y += 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("FPS Optimizer: " + (cfg.fpsOptimizerEnabled ? "ACIK" : "KAPALI")),
                btn -> {
                    cfg.fpsOptimizerEnabled = !cfg.fpsOptimizerEnabled;
                    btn.setMessage(Text.literal("FPS Optimizer: " + (cfg.fpsOptimizerEnabled ? "ACIK" : "KAPALI")));
                    cfg.save();
                    FpsOptimizer.apply(mc);
                }).dimensions(centerX, y, 200, 20).build());

        y += 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("Bulutlari Kapat: " + (cfg.disableClouds ? "ACIK" : "KAPALI")),
                btn -> {
                    cfg.disableClouds = !cfg.disableClouds;
                    btn.setMessage(Text.literal("Bulutlari Kapat: " + (cfg.disableClouds ? "ACIK" : "KAPALI")));
                    cfg.save();
                    FpsOptimizer.apply(mc);
                }).dimensions(centerX, y, 200, 20).build());

        y += 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("Golgeleri Kapat: " + (cfg.disableEntityShadows ? "ACIK" : "KAPALI")),
                btn -> {
                    cfg.disableEntityShadows = !cfg.disableEntityShadows;
                    btn.setMessage(Text.literal("Golgeleri Kapat: " + (cfg.disableEntityShadows ? "ACIK" : "KAPALI")));
                    cfg.save();
                    FpsOptimizer.apply(mc);
                }).dimensions(centerX, y, 200, 20).build());

        y += 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("Geri"),
                btn -> this.close()
        ).dimensions(centerX, y, 200, 20).build());
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(this.parent);
    }
}
