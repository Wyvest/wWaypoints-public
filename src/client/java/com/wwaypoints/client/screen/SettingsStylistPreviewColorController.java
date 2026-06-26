package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import net.minecraft.client.gui.components.EditBox;

final class SettingsStylistPreviewColorController {
	private SettingsStylistPreviewColorController() {
	}

	static boolean hitSv(SettingsScreen screen, double mouseX, double mouseY) {
		return SettingsComposerPreviewColorModel.hitSv(mouseX, mouseY, screen.stylistHsvSquareX, screen.stylistHsvSquareY, screen.stylistHsvSquareSize);
	}

	static boolean hitHue(SettingsScreen screen, double mouseX, double mouseY) {
		return SettingsComposerPreviewColorModel.hitHue(mouseX, mouseY, screen.stylistHsvHueX, screen.stylistHsvHueY, screen.stylistHsvSquareSize, screen.stylistHsvHueW);
	}

	static void updateSv(SettingsScreen screen, double mouseX, double mouseY) {
		SettingsComposerPreviewColorModel.Hsv hsv = SettingsComposerPreviewColorModel.updateSv(
			mouseX,
			mouseY,
			screen.stylistHsvSquareX,
			screen.stylistHsvSquareY,
			screen.stylistHsvSquareSize,
			screen.stylistPreviewHueDeg
		);
		applyHsv(screen, hsv);
		onPreviewColorChanged(screen);
	}

	static void updateHue(SettingsScreen screen, double mouseY) {
		SettingsComposerPreviewColorModel.Hsv hsv = SettingsComposerPreviewColorModel.updateHue(
			mouseY,
			screen.stylistHsvHueY,
			screen.stylistHsvSquareSize,
			screen.stylistPreviewS,
			screen.stylistPreviewV
		);
		applyHsv(screen, hsv);
		onPreviewColorChanged(screen);
	}

	static void saveAfterStylistChange(SettingsScreen screen) {
		if (!screen.detachedStylistActive()) {
			WaypointsClient.saveConfig();
		}
		WaypointOverlayLabelRenderer.clearSpriteCache();
	}

	static void restoreFromConfig(SettingsScreen screen, ModConfig cfg) {
		applyHsv(
			screen,
			SettingsComposerPreviewColorModel.restoredColor(
				cfg,
				screen.detachedStylistActive(),
				screen.detachedStylistWaypoint,
				new SettingsComposerPreviewColorModel.Hsv(screen.stylistPreviewHueDeg, screen.stylistPreviewS, screen.stylistPreviewV)
			)
		);
	}

	static void onPreviewColorChanged(SettingsScreen screen) {
		ModConfig cfg = WaypointsClient.getConfig();
		int rgb = ColorUtil.hsvToRgb(screen.stylistPreviewHueDeg, screen.stylistPreviewS, screen.stylistPreviewV) & 16777215;
		if (screen.detachedStylistActive() && screen.detachedStylistWaypoint != null) {
			if (screen.detachedStylistWaypoint.getColor() != rgb) {
				screen.detachedStylistWaypoint.setColor(rgb);
				screen.stylistPreviewColorDirty = true;
				screen.stylistLastPreviewColorChangeAtMs = System.currentTimeMillis();
				WaypointsClient.saveWaypoints();
				if (screen.detachedStylistOnSave != null) {
					screen.detachedStylistOnSave.run();
				}
			}
			return;
		}
		if (cfg != null) {
			if (cfg.labelStylistPreviewColorRgb != rgb) {
				cfg.labelStylistPreviewColorRgb = rgb;
				screen.stylistPreviewColorDirty = true;
				screen.stylistLastPreviewColorChangeAtMs = System.currentTimeMillis();
			}
		}
	}

	static void setPreviewRgb(SettingsScreen screen, int rgb) {
		SettingsComposerPreviewColorModel.Hsv hsv = SettingsComposerPreviewColorModel.fromRgb(rgb);
		if (hsv != null) {
			applyHsv(screen, hsv);
			onPreviewColorChanged(screen);
		}
	}

	static void setPreviewHexValue(SettingsScreen screen, EditBox hexBox) {
		SettingsComposerPreviewColorModel.setHexValue(hexBox, screen.stylistPreviewHueDeg, screen.stylistPreviewS, screen.stylistPreviewV);
	}

	static void applyHsv(SettingsScreen screen, SettingsComposerPreviewColorModel.Hsv hsv) {
		if (hsv != null) {
			screen.stylistPreviewHueDeg = hsv.hueDeg();
			screen.stylistPreviewS = hsv.saturation();
			screen.stylistPreviewV = hsv.value();
		}
	}

	static void maybeSavePreviewColor(SettingsScreen screen, boolean force) {
		if (screen.stylistPreviewColorDirty) {
			long now = System.currentTimeMillis();
			if (force || now - screen.stylistLastPreviewColorChangeAtMs >= 250L) {
				screen.stylistPreviewColorDirty = false;
				if (screen.detachedStylistActive()) {
					WaypointsClient.saveWaypoints();
				} else {
					WaypointsClient.saveConfig();
				}
			}
		}
	}
}







