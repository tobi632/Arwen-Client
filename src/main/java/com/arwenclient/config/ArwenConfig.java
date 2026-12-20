package com.arwenclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public class ArwenConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("arwenclient.json");
    private static ArwenConfig instance;

    public boolean elytraTargetEnabled = false;
    public boolean elytraPredict = true;
    public boolean elytraVisual = true;
    public boolean elytraApplyRotation = true;
    public double elytraTargetRange = 64.0;

    public boolean fpsOptimizerEnabled = true;
    public boolean disableClouds = true;
    public boolean disableEntityShadows = true;
    public boolean disableAo = true;
    public boolean disableParticles = false;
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
                    cfg.normalize();
                    instance = cfg;
                    return cfg;
                }
            }
        } catch (Exception ignored) {
        }
        ArwenConfig cfg = new ArwenConfig();
        cfg.normalize();
        cfg.save();
        instance = cfg;
        return cfg;
    }

    public void save() {
        try {
            normalize();
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (Exception ignored) {
        }
    }

    private void normalize() {
        if (elytraTargetRange <= 0.0 || Double.isNaN(elytraTargetRange) || Double.isInfinite(elytraTargetRange)) {
            elytraTargetRange = 64.0;
        }
        if (biomeBlendRadius < 0) {
            biomeBlendRadius = 0;
        } else if (biomeBlendRadius > 7) {
            biomeBlendRadius = 7;
        }
        if (language == null || (!language.equalsIgnoreCase("tr") && !language.equalsIgnoreCase("en"))) {
            language = "en";
        } else {
            language = language.toLowerCase();
        }
    }
}
