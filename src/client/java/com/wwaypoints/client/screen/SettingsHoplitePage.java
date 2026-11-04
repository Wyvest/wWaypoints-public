package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.protocol.WaypointsFeature;
import net.minecraft.network.chat.Component;

final class SettingsHoplitePage {
	private SettingsHoplitePage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = startY;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			y = SettingsContentRows.addHeader(screen, y, "Hoplite");
			y = SettingsContentRows.addToggleRow(screen, 
				y, btnH, rowGap, "Enable Hoplite features", "Master switch for all Hoplite integration features.", () -> cfg.hopliteEnabled, v -> {
					applyMasterToggle(cfg, v);
					WaypointsClient.saveConfig();
					screen.refreshPage();
				}, true
			);
			y = SettingsContentRows.addToggleRowWithButton(screen,
				y, btnH, rowGap, "Auto supply drop waypoints", "Automatically creates supply drop waypoints.", () -> cfg.hopliteAutoSupplyDropWaypoints, v -> {
					cfg.hopliteAutoSupplyDropWaypoints = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled, "Configure", () -> screen.openSpecialLabelStylist(HopliteAppearanceScreen.Kind.SUPPLY_DROP)
			);
			y = SettingsContentRows.addToggleRowWithButton(screen,
				y, btnH, rowGap, "Auto pick waypoint", "Creates a waypoint when you auto-pick a block.", () -> cfg.hopliteAutoPickCreatesWaypoint, v -> {
					cfg.hopliteAutoPickCreatesWaypoint = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled, "Configure", () -> screen.openSpecialLabelStylist(HopliteAppearanceScreen.Kind.AUTO_PICK)
			);
			y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			y = SettingsContentRows.addHeader(screen, y, "Party");
			y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Party Management",
				"Sync parties you host with an automatically generated Party Folder.",
				() -> cfg.hoplitePartyManagement, v -> {
					cfg.hoplitePartyManagement = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled);
			y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Add New Waypoints to Party",
				"Puts new waypoints from the menu or keybinds in your username folder inside the active Party Folder.",
				() -> cfg.hopliteNewWaypointsToParty, v -> {
					cfg.hopliteNewWaypointsToParty = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled && cfg.hoplitePartyManagement);
			SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Allow Party Members to Warp for Me",
				"When you lead a Patreon-powered party, let members run /p warp through you. Teammate requests share a server-enforced 15-second cooldown. Your own warps have no cooldown.",
				() -> cfg.hopliteAllowPartyWarp, v -> {
					cfg.hopliteAllowPartyWarp = v;
					WaypointsClient.saveConfig();
				}, () -> cfg.hopliteEnabled && cfg.hoplitePartyManagement);
		}
	}

	static void applyMasterToggle(ModConfig config, boolean enabled) {
		config.hopliteEnabled = enabled;
		if (!enabled) {
			config.hoplitePartyManagement = false;
		}
	}

	static void buildExtras(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = startY;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			Runnable openToggleSneakOptions = () -> ScreenPopupHost.open(screen, new ToggleSneakConfigScreen(screen));
			y = SettingsContentRows.addSettingRow(screen,
				y,
				btnH,
				rowGap,
				"Toggle Sneak Options",
				"Configure toggle sneak behavior.",
				new UiButton(0, 0, 120, btnH, Component.literal("Configure"), openToggleSneakOptions),
				openToggleSneakOptions
			);
			y = SettingsContentRows.addToggleRowWithKeybindButton(screen,
				y, btnH, rowGap, "Disable Sign GUI popup", "When ON, placing signs will not open the sign editor. A server can turn this feature off.",
				// ON means the mod is suppressing the sign editor, which is exactly suppressesSignEditor: so a server
				// that blocks sign modifications reads OFF and the row is locked, off both visually and technically,
				// while "everything off" stays vanilla. The saved preference is preserved for allowing servers.
				() -> ServerFeaturePolicy.suppressesSignEditor(cfg), v -> {
					cfg.signGuiPopup = !v;
					WaypointsClient.saveConfig();
				}, ServerFeaturePolicy.allows(WaypointsFeature.SIGN_MODIFICATIONS), WaypointsClient.getSignGuiPopupToggleKey()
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







