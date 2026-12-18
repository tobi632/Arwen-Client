package com.arwen;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ArwenClientMod implements ClientModInitializer {
    public static final String MOD_ID = "arwen-client";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("ArwenClient initialized.");
    }
}
