package com.wwaypoints.client;

import com.wwaypoints.client.compat.LoaderPlatform;

public final class RenderBackendCompatibility {
	private static final boolean VULKANMOD_LOADED = LoaderPlatform.isModLoaded("vulkanmod");

	private RenderBackendCompatibility() {
	}

	public static boolean supportsOpenGlGuiSamplers() {
		return !VULKANMOD_LOADED;
	}
}
