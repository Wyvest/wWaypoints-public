package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import net.minecraft.util.Mth;

public final class UiConfigValues {
	private UiConfigValues() {
	}

	public static int percent(int value) {
		return Mth.clamp(value, 0, 100);
	}

	public static int menuBackgroundDarknessPercent(ModConfig config, int fallback) {
		return config != null ? percent(config.menuBackgroundDarknessPercent) : percent(fallback);
	}
}
