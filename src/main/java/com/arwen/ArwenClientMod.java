package com.arwenclient;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ArwenClientMod implements ClientModInitializer {
    public static final String MOD_ID = "arwenclient";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("ArwenClient initialized cleanly.");
    }
}
