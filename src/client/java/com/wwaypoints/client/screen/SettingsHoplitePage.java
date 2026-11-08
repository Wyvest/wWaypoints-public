package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.protocol.WaypointsFeature;

final class SettingsHoplitePage {
	private SettingsHoplitePage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = startY;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			y = SettingsContentRows.addHeader(screen, y, "Hoplite");
			y = SettingsContentRows.addToggleRow(screen,
				y, btnH, rowGap, "Enable Hoplite features", "Master switch for all Hoplite integration features.", SettingsDefaults.toggle(() -> cfg.hopliteEnabled, SettingsDefaults.CONFIG.hopliteEnabled), v -> {
					applyMasterToggle(cfg, v);
					WaypointsClient.saveConfig();
					screen.refreshPage();
				}, true
			);
			y = SettingsContentRows.addToggleRowWithButton(screen,
				y, btnH, rowGap, "Auto supply drop waypoints", "Automatically creates supply drop waypoints.", SettingsDefaults.toggle(() -> cfg.hopliteAutoSupplyDropWaypoints, SettingsDefaults.CONFIG.hopliteAutoSupplyDropWaypoints), v -> {
					cfg.hopliteAutoSupplyDropWaypoints = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled, "Configure", () -> screen.openSpecialLabelStylist(HopliteAppearanceScreen.Kind.SUPPLY_DROP)
			);
			y = SettingsContentRows.addToggleRowWithButton(screen,
				y, btnH, rowGap, "Auto pick waypoint", "Creates a waypoint when you auto-pick a block.", SettingsDefaults.toggle(() -> cfg.hopliteAutoPickCreatesWaypoint, SettingsDefaults.CONFIG.hopliteAutoPickCreatesWaypoint), v -> {
					cfg.hopliteAutoPickCreatesWaypoint = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled, "Configure", () -> screen.openSpecialLabelStylist(HopliteAppearanceScreen.Kind.AUTO_PICK)
			);
			y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			y = SettingsContentRows.addHeader(screen, y, "Party");
			y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Party Management",
				"Sync parties you host with an automatically generated Party Folder.",
				SettingsDefaults.toggle(() -> cfg.hoplitePartyManagement, SettingsDefaults.CONFIG.hoplitePartyManagement), v -> {
					cfg.hoplitePartyManagement = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled);
			y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Add New Waypoints to Party",
				"Puts new waypoints from the menu or keybinds in your username folder inside the active Party Folder.",
				SettingsDefaults.toggle(() -> cfg.hopliteNewWaypointsToParty, SettingsDefaults.CONFIG.hopliteNewWaypointsToParty), v -> {
					cfg.hopliteNewWaypointsToParty = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled && cfg.hoplitePartyManagement);
			SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Allow Party Members to Warp for Me",
				"Let party members use /p warp through you when you lead a Patreon-powered party. Members share a 15-second cooldown. Your warps have no cooldown.",
				SettingsDefaults.toggle(() -> cfg.hopliteAllowPartyWarp, SettingsDefaults.CONFIG.hopliteAllowPartyWarp), v -> {
					cfg.hopliteAllowPartyWarp = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled && cfg.hoplitePartyManagement);
		}
	}

	static void applyMasterToggle(ModConfig config, boolean enabled) {
		config.hopliteEnabled = enabled;
	}

	static void buildExtras(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = SettingsContentRows.addHeader(screen, startY, "Gameplay utilities");
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			y = SettingsContentRows.addToggleRowWithKeybindButton(screen,
				y, btnH, rowGap, "Disable Sign GUI popup", "When ON, placing signs will not open the sign editor. A server can turn this feature off.",
				// ON means the mod is suppressing the sign editor, which is exactly suppressesSignEditor: so a server
				// that blocks sign modifications reads OFF and the row is locked, off both visually and technically,
				// while "everything off" stays vanilla. The saved preference is preserved for allowing servers.
				SettingsDefaults.toggle(() -> ServerFeaturePolicy.suppressesSignEditor(cfg), () -> !cfg.signGuiPopup, !SettingsDefaults.CONFIG.signGuiPopup), v -> {
					cfg.signGuiPopup = !v;
					WaypointsClient.saveConfig();
				}, new SettingsServerRestriction(WaypointsFeature.SIGN_MODIFICATIONS), WaypointsClient.getSignGuiPopupToggleKey()
			);
			y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Nick Hider",
				"Show your real Minecraft account name, skin and cape locally instead of a server nick. Other players still see the server's identity.",
				SettingsDefaults.toggle(() -> cfg.nickHider, SettingsDefaults.CONFIG.nickHider), v -> {
					cfg.nickHider = v;
					WaypointsClient.saveConfig();
				}, true);
			y = SettingsContentRows.addToggleRow(screen,
				y,
				btnH,
				rowGap,
				"Show hidden potion effects (HUD)",
				"When ON, effects with hideParticles=true still show on the HUD.",
				SettingsDefaults.toggle(() -> cfg.showHiddenPotionEffectsOnHud, SettingsDefaults.CONFIG.showHiddenPotionEffectsOnHud),
				v -> {
					cfg.showHiddenPotionEffectsOnHud = v;
					WaypointsClient.saveConfig();
				},
				true
			);
			y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			SettingsToggleSneakSection.build(screen, cfg, y, btnH, rowGap);
		}
	}
}







