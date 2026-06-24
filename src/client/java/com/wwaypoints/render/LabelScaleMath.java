package com.wwaypoints.render;

import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.util.Mth;

final class LabelScaleMath {
	private static final float DEFAULT_COMP_TOTAL_PX = 32.0f;

	private LabelScaleMath() {
	}

	static float computeFinalScaleDefault(float userScale, double camDistance, LabelPresetStore.CurveParams curve) {
		return computeFinalScale(userScale, camDistance, DEFAULT_COMP_TOTAL_PX, curve);
	}

	static float computeFinalScale(float userScale, double camDistance, float compTotalPx, LabelPresetStore.CurveParams curve) {
		double distance = Math.max(0.01, camDistance);
		float mul = universalScaleMul(distance);
		float scale = mul * userScale;
		return Mth.clamp(scale, 0.01F, 200.0F);
	}

	/**
	 * Universal scale multiplier at a distance. The current rendering protocol applies this as a
	 * pure multiplier on each label's natural composition size.
	 */
	private static float universalScaleMul(double distance) {
		double d = Math.max(0.01, distance);
		double x = Math.log10(d);
		double s1 = 1.0 / (1.0 + Math.exp(2.8 * (x - 1.4)));
		double s2 = 1.0 / (1.0 + Math.exp(2.5 * (x - 4.0)));
		double percent = 33.0 + 43.0 * s1 + 27.0 * s2;
		return (float) (percent / 100.0);
	}
}
