package com.wwaypoints.client.screen;

import net.minecraft.util.Mth;

import java.util.Locale;

final class WaypointScaleExponentMath {
	static final double UI_MIN = 0.01;
	static final double UI_MAX = 0.60;
	private static final double LN_MIN = Math.log(UI_MIN);
	private static final double LN_RANGE = Math.log(UI_MAX) - LN_MIN;

	private WaypointScaleExponentMath() {
	}

	static double sliderToExponent(double p01) {
		double p = Mth.clamp(p01, 0.0, 1.0);
		return Math.exp(LN_MIN + p * LN_RANGE);
	}

	static double exponentToSlider(double exponent) {
		double exp = Mth.clamp(exponent, UI_MIN, UI_MAX);
		return Mth.clamp((Math.log(exp) - LN_MIN) / LN_RANGE, 0.0, 1.0);
	}

	static double clampExponent(double exponent) {
		return Mth.clamp(exponent, UI_MIN, UI_MAX);
	}

	static String formatForUi(double exponent) {
		if (!Double.isFinite(exponent)) {
			return "?";
		}
		String raw = String.format(Locale.ROOT, "%.2f", exponent);
		int i = raw.length();
		while (i > 0 && raw.charAt(i - 1) == '0') {
			i--;
		}
		if (i > 0 && raw.charAt(i - 1) == '.') {
			i--;
		}
		return raw.substring(0, Math.max(1, i));
	}
}
