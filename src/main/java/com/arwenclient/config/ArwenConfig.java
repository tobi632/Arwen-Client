package com.arwenclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ArwenConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("arwenclient.json");

    public boolean elytraTargetEnabled = true;
    public float elytraPredict = 2.0f;
    public boolean elytraVisual = true;

    public boolean fpsOptimizerEnabled = true;
    public boolean disableParticles = false;
    public boolean disableClouds = true;
    public boolean disableEntityShadows = true;

    private static ArwenConfig instance;

    public static ArwenConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    public static ArwenConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                ArwenConfig cfg = GSON.fromJson(json, ArwenConfig.class);
                if (cfg != null) return cfg;
            } catch (IOException ignored) {
            }
        }
        ArwenConfig cfg = new ArwenConfig();
        cfg.save();
        return cfg;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException ignored) {
        }
    }
}

