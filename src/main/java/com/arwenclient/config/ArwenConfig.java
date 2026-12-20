package com.arwenclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public class ArwenConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("arwenclient.json");
    private static ArwenConfig instance;

    public boolean elytraTargetEnabled = false;
    public boolean elytraPredict = true;
    public boolean elytraVisual = true;
    public boolean elytraApplyRotation = true;
    public double elytraTargetRange = 64.0;

    public boolean fpsOptimizerEnabled = true;
    public boolean disableClouds = true;
    public boolean disableEntityShadows = true;
    public boolean disableParticles = false;
    public boolean disableAo = true;
    public int biomeBlendRadius = 0;

    public String language = "en";

    public static ArwenConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    public static ArwenConfig load() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                String json = Files.readString(CONFIG_PATH);
                ArwenConfig cfg = GSON.fromJson(json, ArwenConfig.class);
                if (cfg != null) {
                    if (cfg.language == null || (!cfg.language.equals("tr") && !cfg.language.equals("en"))) {
                        cfg.language = "en";
                    }
                    return cfg;
                }
            }
        } catch (Exception ignored) {
        }
        ArwenConfig cfg = new ArwenConfig();
        cfg.save();
        return cfg;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (Exception ignored) {
        }
    }
}
