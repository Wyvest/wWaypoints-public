package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;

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
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Keybind", "Cycles through waypoint visibility modes.", WaypointsClient.getHideWaypointsKey());
			y = addCycleOptionsRow(screen, y, btnH, rowGap, cfg);
			y += 10;
			y = SettingsContentRows.addHeaderLink(screen, y, "Extras", SettingsScreen.Page.HOPLITE_EXTRAS);
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Toggle Sneak", "Toggles sneak on or off.", WaypointsClient.getToggleSneakKey(), () -> screen.openChildScreen(new ToggleSneakConfigScreen(screen)));
			SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Sign GUI popup", "Toggles the Sign GUI popup feature on or off.", WaypointsClient.getSignGuiPopupToggleKey());
		}
	}

	private static int addCycleOptionsRow(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg) {
		String label = "Cycle Options";
		String description = "Press the keybind to cycle through these options from left to right.";
		if (!screen.matchesSearchRow(label, description)) {
			return y;
		}
		y = screen.flushSearchHeaders(y);
		int pad = screen.searchFilterMode ? 20 : 14;
		int innerX = screen.panelLeft() + pad;
		int innerW = Math.max(1, screen.panelWidth() - pad * 2);
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(screen, y, label, description, innerX, innerW, rowH);
		screen.searchRowTextAllowed = false;

		int editorY = y + rowH + extra + 4;
		HideWaypointCycleEditor cycleEditor = new HideWaypointCycleEditor(innerX, editorY, innerW, 58, cfg);
		screen.addSettingsWidget(cycleEditor);
		if (screen.searchFilterMode) {
			String meta = screen.currentSearchMetaLine();
			screen.addSearchJumpTarget(meta, label, innerX, y, innerW, rowH);
		} else if (screen.matchesJumpHighlight(label)) {
			screen.setJumpHighlightBounds(innerX - 6, y - 3, innerW + 12, cycleEditor.getY() + cycleEditor.getHeight() - y + 6);
		}
		return cycleEditor.getY() + cycleEditor.getHeight() + rowGap + screen.searchResultExtraGap();
	}
}







