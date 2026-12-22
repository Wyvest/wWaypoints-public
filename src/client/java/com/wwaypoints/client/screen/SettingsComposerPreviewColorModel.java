package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.gui.components.EditBox;

final class SettingsComposerPreviewColorModel {
	private SettingsComposerPreviewColorModel() {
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







