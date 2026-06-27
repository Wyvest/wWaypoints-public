package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;

final class SettingsQuickControlsPage {
	private SettingsQuickControlsPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = SettingsContentRows.addHeader(screen, startY, "Quick Settings");
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			if (cfg.perWaypointEditor == null) {
				cfg.perWaypointEditor = new ModConfig.PerWaypointEditorCustomization();
			}
			int pad = 14;
			int introExtra = SettingsContentRows.addRowText(screen, 
				y,
				"Choose which overrides appear in the waypoint editor",
				"Unchecked controls are hidden in the waypoint editor.",
				screen.panelLeft() + pad,
				screen.panelWidth() - pad * 2,
				btnH
			);
			y += btnH + rowGap + 6 + introExtra;
			y += 6;
			y = SettingsContentRows.addHeader(screen, y, "Label");
			y = SettingsContentRows.addToggleRow(screen, 
				y,
				btnH,
				rowGap,
				"Label Fade Range",
				"Quick override in the waypoint editor.",
				() -> Boolean.TRUE.equals(cfg.perWaypointEditor.quickLabelFadeRange),
				v -> {
					cfg.perWaypointEditor.quickLabelFadeRange = v;
					WaypointsClient.saveConfig();
				},
				true
			);
			y += 6;
			y = SettingsContentRows.addHeader(screen, y, "Block");
			y = SettingsContentRows.addToggleRow(screen, 
				y, btnH, rowGap, "Render Through Walls", "Quick override in the waypoint editor.", () -> cfg.perWaypointEditor.quickBlockThroughWalls, v -> {
					cfg.perWaypointEditor.quickBlockThroughWalls = v;
					WaypointsClient.saveConfig();
				}, true
			);
			SettingsContentRows.addToggleRow(screen, 
				y, btnH, rowGap, "Outline Thickness", "Quick override in the waypoint editor.", () -> cfg.perWaypointEditor.quickOutlineThickness, v -> {
					cfg.perWaypointEditor.quickOutlineThickness = v;
					WaypointsClient.saveConfig();
				}, true
			);
		}
	}
}







