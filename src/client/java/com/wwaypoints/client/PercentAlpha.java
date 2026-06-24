package com.wwaypoints.client;

import net.minecraft.util.Mth;

public final class PercentAlpha {
	private PercentAlpha() {
	}

	public static int toAlpha(int percent, int defaultAlpha) {
		if (percent < 0) {
			return defaultAlpha;
		}
		return (int) Math.round((Mth.clamp(percent, 0, 100) / 100.0) * 255.0);
	}
}
