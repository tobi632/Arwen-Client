package com.arwenclient.gui;

import com.arwenclient.config.ArwenConfig;
import com.arwenclient.module.render.FpsOptimizer;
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
        int centerX = this.width / 2 - 100;
        int y = this.height / 4;

        addDrawableChild(ButtonWidget.builder(
                Text.literal("ElytraTarget: " + (cfg.elytraTargetEnabled ? "AÇIK" : "KAPALI")),
                btn -> {
                    cfg.elytraTargetEnabled = !cfg.elytraTargetEnabled;
                    btn.setMessage(Text.literal("ElytraTarget: " + (cfg.elytraTargetEnabled ? "AÇIK" : "KAPALI")));
                    cfg.save();
                }).dimensions(centerX, y, 200, 20).build());

        y += 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("FPS Optimizer: " + (cfg.fpsOptimizerEnabled ? "AÇIK" : "KAPALI")),
                btn -> {
                    cfg.fpsOptimizerEnabled = !cfg.fpsOptimizerEnabled;
                    btn.setMessage(Text.literal("FPS Optimizer: " + (cfg.fpsOptimizerEnabled ? "AÇIK" : "KAPALI")));
                    cfg.save();
                    FpsOptimizer.apply(this.client);
                }).dimensions(centerX, y, 200, 20).build());

        y += 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("Bulutları Kapat: " + (cfg.disableClouds ? "AÇIK" : "KAPALI")),
                btn -> {
                    cfg.disableClouds = !cfg.disableClouds;
                    btn.setMessage(Text.literal("Bulutları Kapat: " + (cfg.disableClouds ? "AÇIK" : "KAPALI")));
                    cfg.save();
                    FpsOptimizer.apply(this.client);
                }).dimensions(centerX, y, 200, 20).build());

        y += 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("Partikülleri Azalt: " + (cfg.disableParticles ? "AÇIK" : "KAPALI")),
                btn -> {
                    cfg.disableParticles = !cfg.disableParticles;
                    btn.setMessage(Text.literal("Partikülleri Azalt: " + (cfg.disableParticles ? "AÇIK" : "KAPALI")));
                    cfg.save();
                    FpsOptimizer.apply(this.client);
                }).dimensions(centerX, y, 200, 20).build());

        y += 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("Geri"),
                btn -> this.close()
        ).dimensions(centerX, y, 200, 20).build());
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }
}
