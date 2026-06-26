package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

final class SettingsKeybindsPage {
	private SettingsKeybindsPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			int y = SettingsContentRows.addHeader(screen, startY, "wWaypoints");
			y = SettingsContentRows.addKeybindRow(screen, 
				y, btnH, rowGap, "Create waypoint", "Creates a waypoint at your target or current position.", WaypointsClient.getCreateWaypointKey()
			);
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Open waypoint menu", "Opens the waypoint list/menu.", WaypointsClient.getOpenWaypointMenuKey());
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Open settings", "Opens wWaypoints settings.", WaypointsClient.getOpenWaypointSettingsKey());
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Clear unlocked", "Prompts to clear unlocked waypoints.", WaypointsClient.getClearUnlockedKey());
			y += 10;
			y = SettingsContentRows.addHeader(screen, y, "Hide Waypoints");
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Keybind", "Toggles the hide-threshold filter for waypoints.", WaypointsClient.getHideWaypointsKey());
			AbstractSliderButton hideThreshold = new RangedIntSlider(0, 0, 10, btnH, () -> Math.max(0, cfg.hideWaypointsDistanceThreshold), v -> {
				cfg.hideWaypointsDistanceThreshold = Math.max(0, Math.min(100000, v));
				WaypointsClient.saveConfig();
			}, 0, 1000, 1, v -> Component.literal(Integer.toString(Math.max(0, v))), 0);
			y = SettingsContentRows.addSettingRow(screen, 
				y, btnH, rowGap, "Threshold", "Used by the Hide Waypoints keybind: while active, hide items farther than this (0 = hide all).", hideThreshold
			);
			y += 10;
			y = SettingsContentRows.addHeaderLink(screen, y, "Extras", SettingsScreen.Page.HOPLITE_EXTRAS);
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Toggle Sneak", "Toggles sneak on or off.", WaypointsClient.getToggleSneakKey(), () -> screen.openChildScreen(new ToggleSneakConfigScreen(screen)));
			SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Sign GUI popup", "Toggles the Sign GUI popup feature on or off.", WaypointsClient.getSignGuiPopupToggleKey());
		}
	}
}







