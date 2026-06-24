package com.wwaypoints;

import net.fabricmc.api.ModInitializer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WaypointsMod implements ModInitializer {
	public static final String MOD_ID = "wwaypoints";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("wWaypoints mod initialized");
	}
}

