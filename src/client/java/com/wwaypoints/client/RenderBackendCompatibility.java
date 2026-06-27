package com.wwaypoints.client;

import net.fabricmc.loader.api.FabricLoader;

public final class RenderBackendCompatibility {
	private static final boolean VULKANMOD_LOADED = FabricLoader.getInstance().isModLoaded("vulkanmod");

	private RenderBackendCompatibility() {
	}

	public static boolean supportsOpenGlGuiSamplers() {
		return !VULKANMOD_LOADED;
	}
}
