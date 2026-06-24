package com.wwaypoints.client;

import net.minecraft.util.Mth;

public final class ColorUtil {
	private ColorUtil() {
	}

	public static int clampChannel(int value) {
		return Mth.clamp(value, 0, 255);
	}

	public static int hsvToRgb(float hueDeg, float saturation, float value) {
		float h = hueDeg % 360.0f;
		if (h < 0.0f) h += 360.0f;
		float s = Mth.clamp(saturation, 0.0f, 1.0f);
		float v = Mth.clamp(value, 0.0f, 1.0f);

		if (s <= 0.000001f) {
			int gray = clampChannel(Math.round(v * 255.0f));
			return (gray << 16) | (gray << 8) | gray;
		}

		float hf = h / 60.0f;
		int sector = Mth.floor(hf);
		float f = hf - sector;

		float p = v * (1.0f - s);
		float q = v * (1.0f - s * f);
		float t = v * (1.0f - s * (1.0f - f));

		float r;
		float g;
		float b;
		switch (sector) {
			case 0 -> {
				r = v;
				g = t;
				b = p;
			}
			case 1 -> {
				r = q;
				g = v;
				b = p;
			}
			case 2 -> {
				r = p;
				g = v;
				b = t;
			}
			case 3 -> {
				r = p;
				g = q;
				b = v;
			}
			case 4 -> {
				r = t;
				g = p;
				b = v;
			}
			default -> {
				r = v;
				g = p;
				b = q;
			}
		}

		int ir = clampChannel(Math.round(r * 255.0f));
		int ig = clampChannel(Math.round(g * 255.0f));
		int ib = clampChannel(Math.round(b * 255.0f));
		return (ir << 16) | (ig << 8) | ib;
	}

	/**
	 * @return {hueDeg 0..360, saturation 0..1, value 0..1}
	 */
	public static float[] rgbToHsv(int rgb) {
		int r8 = (rgb >> 16) & 0xFF;
		int g8 = (rgb >> 8) & 0xFF;
		int b8 = rgb & 0xFF;

		float r = r8 / 255.0f;
		float g = g8 / 255.0f;
		float b = b8 / 255.0f;

		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float delta = max - min;

		float h;
		if (delta <= 0.000001f) {
			h = 0.0f;
		} else if (max == r) {
			h = 60.0f * (((g - b) / delta) % 6.0f);
		} else if (max == g) {
			h = 60.0f * (((b - r) / delta) + 2.0f);
		} else {
			h = 60.0f * (((r - g) / delta) + 4.0f);
		}
		if (h < 0.0f) h += 360.0f;

		float s = max <= 0.000001f ? 0.0f : (delta / max);
		float v = max;
		return new float[] {h, s, v};
	}
}

