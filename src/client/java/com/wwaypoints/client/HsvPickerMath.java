package com.wwaypoints.client;

import net.minecraft.util.Mth;

public final class HsvPickerMath {
	private HsvPickerMath() {
	}

	public static SaturationValue saturationValue(
		double mouseX,
		double mouseY,
		double left,
		double top,
		double pixelSpan
	) {
		double span = Math.max(1.0, pixelSpan);
		float saturation = (float) Mth.clamp((mouseX - left) / span, 0.0, 1.0);
		float value = 1.0f - (float) Mth.clamp((mouseY - top) / span, 0.0, 1.0);
		return new SaturationValue(saturation, value);
	}

	public static float hueDegrees(double mouseY, double top, double pixelSpan) {
		double span = Math.max(1.0, pixelSpan);
		return (float) (Mth.clamp((mouseY - top) / span, 0.0, 1.0) * 360.0);
	}

	public record SaturationValue(float saturation, float value) {
	}
}
