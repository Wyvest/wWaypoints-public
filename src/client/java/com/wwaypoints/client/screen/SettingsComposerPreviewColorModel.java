package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.HsvPickerMath;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.gui.components.EditBox;

final class SettingsComposerPreviewColorModel {
	private SettingsComposerPreviewColorModel() {
	}

	static boolean hitSv(double mouseX, double mouseY, int x, int y, int size) {
		return mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
	}

	static boolean hitHue(double mouseX, double mouseY, int x, int y, int size, int width) {
		int w = Math.max(10, width);
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + size;
	}

	static Hsv updateSv(double mouseX, double mouseY, int x, int y, int size, float hueDeg) {
		HsvPickerMath.SaturationValue point = HsvPickerMath.saturationValue(mouseX, mouseY, x, y, size - 1.0);
		return new Hsv(hueDeg, point.saturation(), point.value());
	}

	static Hsv updateHue(double mouseY, int y, int size, float saturation, float value) {
		return new Hsv(HsvPickerMath.hueDegrees(mouseY, y, size - 1.0), saturation, value);
	}

	static Hsv restoredColor(ModConfig cfg, boolean detachedActive, Waypoint detachedWaypoint, Hsv fallback) {
		if (detachedActive && detachedWaypoint != null) {
			Hsv hsv = fromRgb(detachedWaypoint.getColor() & 16777215);
			return hsv != null ? hsv : fallback;
		}
		if (cfg != null) {
			int rgb = cfg.labelStylistPreviewColorRgb;
			if (rgb >= 0) {
				Hsv hsv = fromRgb(rgb & 16777215);
				return hsv != null ? hsv : fallback;
			}
		}
		return fallback;
	}

	static Hsv fromRgb(int rgb) {
		float[] hsv = ColorUtil.rgbToHsv(rgb & 0xFFFFFF);
		return hsv != null && hsv.length >= 3 ? new Hsv(hsv[0], hsv[1], hsv[2]) : null;
	}

	static void setHexValue(EditBox hexBox, float hueDeg, float saturation, float value) {
		if (hexBox != null && !hexBox.isFocused()) {
			int rgb = ColorUtil.hsvToRgb(hueDeg, saturation, value) & 0xFFFFFF;
			hexBox.setValue(HexColorText.format(rgb));
		}
	}

	record Hsv(float hueDeg, float saturation, float value) {
	}
}







