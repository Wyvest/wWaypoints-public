package com.wwaypoints;

//? if fabric
import net.fabricmc.api.ModInitializer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WaypointsMod
	//? if fabric
	implements ModInitializer
{
	public static final String MOD_ID = "wwaypoints";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static boolean initialized;

	public static synchronized void init() {
		if (initialized) return;
		initialized = true;
		LOGGER.info("wWaypoints mod initialized");
	}

	//? if fabric
	@Override
	public void onInitialize() {
		init();
	}
}

