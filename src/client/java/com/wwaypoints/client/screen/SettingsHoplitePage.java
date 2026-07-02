package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;

final class SettingsHoplitePage {
	private SettingsHoplitePage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = startY;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			y = SettingsContentRows.addToggleRow(screen, 
				y, btnH, rowGap, "Enable Hoplite features", "Master switch for Hoplite-related waypoints and tagging.", () -> cfg.hopliteEnabled, v -> {
					cfg.hopliteEnabled = v;
					WaypointsClient.saveConfig();
					screen.scheduleDeferredRefresh();
				}, true
			);
			if (cfg.hopliteEnabled) {
				y = SettingsContentRows.addHeader(screen, y, "Auto supply drop");
				y = SettingsContentRows.addToggleRowWithButton(screen, 
					y, btnH, rowGap, "Create waypoints", "Automatically creates supply drop waypoints.", () -> cfg.hopliteAutoSupplyDropWaypoints, v -> {
						cfg.hopliteAutoSupplyDropWaypoints = v;
						WaypointsClient.saveConfig();
					}, true, "Configure", () -> screen.openSpecialLabelStylist(HopliteAppearanceScreen.Kind.SUPPLY_DROP)
				);
				y = SettingsContentRows.addSectionSpacer(screen, y, 10);
				y = SettingsContentRows.addHeader(screen, y, "Auto pick");
				SettingsContentRows.addToggleRowWithButton(screen, 
					y, btnH, rowGap, "Create waypoints", "Creates a waypoint when you auto-pick an item.", () -> cfg.hopliteAutoPickCreatesWaypoint, v -> {
						cfg.hopliteAutoPickCreatesWaypoint = v;
						WaypointsClient.saveConfig();
					}, true, "Configure", () -> screen.openSpecialLabelStylist(HopliteAppearanceScreen.Kind.AUTO_PICK)
				);
			}
		}
	}

	static void buildExtras(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = startY;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			y = SettingsContentRows.addToggleRowWithButton(screen, 
				y, btnH, rowGap, "Toggle Sneak Improvements", "Improvements to toggle sneak.", () -> cfg.toggleSneakImprovements, v -> {
					cfg.toggleSneakImprovements = v;
					WaypointsClient.saveConfig();
				}, true, "Configure", () -> ScreenPopupHost.open(screen, new ToggleSneakConfigScreen(screen))
			);
			y = SettingsContentRows.addToggleRowWithKeybindButton(screen, 
				y, btnH, rowGap, "Sign GUI popup", "When OFF, placing signs will not open the sign editor.", () -> cfg.signGuiPopup, v -> {
					cfg.signGuiPopup = v;
					WaypointsClient.saveConfig();
				}, true, WaypointsClient.getSignGuiPopupToggleKey()
			);
			SettingsContentRows.addToggleRow(screen, 
				y,
				btnH,
				rowGap,
				"Show hidden potion effects (HUD)",
				"When ON, effects with hideParticles=true still show on the HUD.",
				() -> cfg.showHiddenPotionEffectsOnHud,
				v -> {
					cfg.showHiddenPotionEffectsOnHud = v;
					WaypointsClient.saveConfig();
				},
				true
			);
		}
	}
}







