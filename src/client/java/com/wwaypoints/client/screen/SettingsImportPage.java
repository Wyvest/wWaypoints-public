package com.wwaypoints.client.screen;

import com.wwaypoints.importers.xaero.XaeroImportScreen;
import net.minecraft.network.chat.Component;

final class SettingsImportPage {
	private SettingsImportPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap, boolean searchIndexingMode, int importSubTab) {
		int y = startY;
		boolean showWaypoints = searchIndexingMode || importSubTab == 0;
		boolean showSettings = searchIndexingMode || importSubTab == 1;
		if (searchIndexingMode || importSubTab == 2) {
			y = SettingsContentRows.addHeader(screen, y, "Cloud");
			UiButton cloud = new UiButton(0, 0, 10, btnH, Component.literal("Manage"),
				() -> ScreenPopupHost.open(screen, new CloudFoldersScreen(screen)));
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Shared folders",
				"Manage your shared folders across all worlds. Maximum 10 owned folders per account.", cloud);
			screen.putTip(cloud, "Stop sharing unused folders to free a slot.", "Existing local copies are kept.");
		}
		if (showWaypoints) {
			y = SettingsContentRows.addHeader(screen, y, "Waypoints");
			UiButton wwaypointsIo = new UiButton(0, 0, 10, btnH, Component.literal("Open"), () -> ScreenPopupHost.open(screen, new ImportExportScreen(screen)));
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Import / Export wWaypoints", "Import/export your wWaypoints data to .wwaypoint files or clipboard.", wwaypointsIo);
			screen.putTip(wwaypointsIo, "Exports current world or all worlds.", "Imports from clipboard or file.");
			UiButton otherWorld = new UiButton(0, 0, 10, btnH, Component.literal("Open"), () -> ScreenPopupHost.open(screen, new ImportFromWorldScreen(screen)));
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Import From Another World", "Import from any recognized waypoint save, including previous LAN sessions and legacy saves.", otherWorld);
			UiButton xaeroImport = new UiButton(0, 0, 10, btnH, Component.literal("Open"), () -> ScreenPopupHost.open(screen, new XaeroImportScreen(screen)));
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Import from Xaero's Minimap", "Imports Xaero minimap waypoints (xaero/minimap or mods/XaeroWaypoints).", xaeroImport);
			screen.putTip(xaeroImport, "Read-only: does not modify Xaero files.");
			y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			y = SettingsContentRows.addHeader(screen, y, "Saves");
			UiButton manageSaves = new UiButton(0, 0, 10, btnH, Component.literal("Manage"),
				() -> ScreenPopupHost.open(screen, ImportFromWorldScreen.manageSaves(screen)));
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Manage Saves",
				"Browse, import, rename labels, or delete waypoint saves for Singleplayer, Servers, and Realms.", manageSaves);
		}

		if (showSettings) {
			if (showWaypoints) {
				y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			}

			y = SettingsContentRows.addHeader(screen, y, "Settings");
			UiButton exportSettings = new UiButton(0, 0, 10, btnH, Component.literal("Save"), screen::exportConfigToFile);
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Export settings", "Saves settings, defaults, pinned icons, and Waypoint Presets to a .wsettings file.", exportSettings);
			UiButton importSettings = new UiButton(0, 0, 10, btnH, Component.literal("Open"), screen::importConfigFromFile);
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Import settings", "Loads settings, defaults, pinned icons, and Waypoint Presets from a .wsettings file.", importSettings);
			y = SettingsContentRows.addSectionSpacer(screen, y, 6);
			y = SettingsContentRows.addHeader(screen, y, "Reset");
			UiButton resetAllBtn = new UiButton(0, 0, 10, btnH, Component.literal("Reset All"), screen::confirmResetAllSettings);
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Reset All Settings", "Resets all wWaypoints settings to defaults.", resetAllBtn);
			screen.putTip(resetAllBtn, "Resets all wWaypoints settings to defaults.");
			UiButton factoryResetBtn = new UiButton(0, 0, 10, btnH, Component.literal("Factory Reset wWaypoints"), screen::confirmFactoryResetAllData, true, UiButton.Style.DANGER);
			y = SettingsContentRows.addSettingRow(
				screen,
				y,
				btnH,
				rowGap,
				"Factory Reset wWaypoints",
				"Deletes all wWaypoints save data, settings, presets, templates, custom icons, and backups.",
				factoryResetBtn
			);
			screen.putTip(factoryResetBtn, "Requires holding the confirmation button for 10 seconds.", "Cannot be undone.");
		}
	}
}







