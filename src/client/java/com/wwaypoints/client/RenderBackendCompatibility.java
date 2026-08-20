package com.wwaypoints.client;

import dev.architectury.platform.Platform;

public final class RenderBackendCompatibility {
	private static final boolean VULKANMOD_LOADED = Platform.isModLoaded("vulkanmod");

	private RenderBackendCompatibility() {
	}

	public static boolean supportsOpenGlGuiSamplers() {
		return !VULKANMOD_LOADED;
	}
}
