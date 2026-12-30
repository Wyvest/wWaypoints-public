package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import java.util.List;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

final class SettingsGeneralPage {
	private SettingsGeneralPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		ModConfig cfg = WaypointsClient.getConfig();
		int y = OneConfigSettingsEntry.enabled() ? startY : addTurnedOffNotice(screen, startY, btnH, rowGap);
		y = SettingsContentRows.addHeader(screen, y, "Waypoint behavior");
		y = addZoomWithFovRow(screen, y, btnH, rowGap, cfg);
		y = addDeathWaypointsRow(screen, y, btnH, rowGap, cfg);
		y = addUseBlockModelRow(screen, y, btnH, rowGap, cfg);
		y = addSortOrderRow(screen, y, btnH, rowGap, cfg);
		y = SettingsContentRows.addSectionSpacer(screen, y, 10);
		addGeneralUiRows(screen, y, btnH, rowGap, cfg);
	}

	private static int addTurnedOffNotice(SettingsScreen screen, int y, int btnH, int rowGap) {
		y = SettingsContentRows.addHeader(screen, y, "OneClient");
		UiButton open = new UiButton(0, 0, 10, btnH, Component.literal("Open"), OneConfigSettingsEntry::openOneClient);
		open.active = OneConfigSettingsEntry.canOpenOneClient();
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "wWaypoints is turned off",
			"Turn it back on in OneClient's mod list to use your waypoints.", open);
		return SettingsContentRows.addSectionSpacer(screen, y, 10);
	}

	private static int addZoomWithFovRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		String zoomLabel = Component.translatable("wwaypoints.setting.zoom_with_fov").getString();
		String zoomDesc = Component.translatable("wwaypoints.setting.zoom_with_fov.tip").getString();
		return SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, zoomLabel, zoomDesc, SettingsDefaults.toggle(() -> cfg.ignoreFov, SettingsDefaults.CONFIG.ignoreFov), SettingsGeneralChanges::zoomWithFov, true);
	}

	private static int addDeathWaypointsRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		return SettingsContentRows.addToggleRowWithButton(screen, 
			y, btnH, rowGap, "Death waypoints", "Create a temporary waypoint at your death location.", SettingsDefaults.toggle(() -> cfg.deathWaypoints, SettingsDefaults.CONFIG.deathWaypoints), SettingsGeneralChanges::deathWaypoints, true, "Configure", () -> screen.openSpecialLabelStylist(HopliteAppearanceScreen.Kind.DEATH)
		);
	}

	private static int addUseBlockModelRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		return SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Use Block Model", "When ON, block highlights fit slabs, stairs, buttons, and similar block shapes.", SettingsDefaults.toggle(() -> cfg.useBlockModel, SettingsDefaults.CONFIG.useBlockModel), v -> {
			if (cfg.useBlockModel == v) {
				return;
			}
			SettingsConfigUndoModel.push(screen, cfg, SettingsConfigUndoModel.Setting.USE_BLOCK_MODEL);
			SettingsGeneralChanges.useBlockModel(v);
		}, true);
	}

	private static int addSortOrderRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		UiDropdown<ModConfig.WaypointMenuSortOrder> sortOrder = new UiDropdown<>(
			0,
			0,
			10,
			btnH,
			List.of(ModConfig.WaypointMenuSortOrder.PROXIMITY, ModConfig.WaypointMenuSortOrder.ALPHABETICAL, ModConfig.WaypointMenuSortOrder.CUSTOM),
			cfg.waypointMenuSortOrder != null ? cfg.waypointMenuSortOrder : ModConfig.WaypointMenuSortOrder.PROXIMITY,
			v -> switch (v) {
				case PROXIMITY -> "Proximity";
				case ALPHABETICAL -> "Alphabetical";
				case CUSTOM -> "Custom";
			},
			v -> {
				cfg.waypointMenuSortOrder = v;
				WaypointsClient.saveConfig();
			}
		);
		sortOrder.withDefault(SettingsDefaults.CONFIG.waypointMenuSortOrder);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Sort order", "Applies on new waypoints and when opening the Waypoints menu.", sortOrder);
	}

	private static int addGeneralUiRows(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		y = SettingsContentRows.addHeader(screen, y, "Interface");
		if (OneConfigSettingsEntry.canMatchOneClient()) {
			y = addThemeRow(screen, y, btnH, rowGap, cfg);
		}
		if (OneConfigSettingsEntry.canOpenOneClient()) {
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "OneClient settings",
				"Open the wWaypoints settings card in OneClient.",
				new UiButton(0, 0, 10, btnH, Component.literal("Open"), OneConfigSettingsEntry::openOneClient));
		}
		float selectedScale = UiScale.normalizeMenuReferenceScale(cfg.waypointMenuGuiScale);
		UiDropdown<Float> menuScale = new UiDropdown<>(
			0,
			0,
			10,
			btnH,
			List.of(
				UiScale.MENU_SCALE_SMALL,
				UiScale.MENU_SCALE_MEDIUM,
				UiScale.MENU_SCALE_LARGE
			),
			selectedScale,
			UiScale::menuReferenceScaleLabel,
			v -> {
				SettingsScaleAnimation.applyUiScaleChangeAnimated(screen, cfg, v != null ? v : UiScale.MENU_SCALE_MEDIUM);
			}
		);
		menuScale.withDefault(SettingsDefaults.CONFIG.waypointMenuGuiScale);
		y = SettingsContentRows.addSettingRow(screen, 
			y,
			btnH,
			rowGap,
			"UI Scale",
			"Menu size. The middle option adapts for lower resolutions.",
			menuScale
		);
		AbstractSliderButton darkness = new PercentSlider(0, 0, 10, btnH, () -> cfg.menuBackgroundDarknessPercent, v -> {
			cfg.menuBackgroundDarknessPercent = UiConfigValues.percent(v);
			WaypointsClient.saveConfig();
		}, v -> Component.literal(v + "%"), 50);
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Menu background darkness", "How dark the backdrop around menus is.", darkness);
		return addAnimationsRow(screen, y, btnH, rowGap, cfg);
	}

	private static int addThemeRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		UiDropdown<Boolean> theme = new UiDropdown<>(0, 0, 10, btnH, List.of(false, true),
			cfg.matchOneClientTheme, follow -> follow ? "Match OneClient" : "wWaypoints",
			follow -> {
				OneConfigSettingsEntry.setFollowOneClient(follow);
				screen.refreshPage();
			});
		theme.withDefault(SettingsDefaults.CONFIG.matchOneClientTheme);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Theme",
			"Use the active OneClient theme. Minecraft themes use the wWaypoints appearance.", theme);
	}

	private static int addAnimationsRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		UiDropdown<ModConfig.UiAnimationMode> animations = new UiDropdown<>(
			0,
			0,
			10,
			btnH,
			List.of(ModConfig.UiAnimationMode.ALL, ModConfig.UiAnimationMode.REDUCED, ModConfig.UiAnimationMode.NONE),
			cfg.uiAnimationMode != null ? cfg.uiAnimationMode : ModConfig.UiAnimationMode.ALL,
			v -> switch (v) {
				case ALL -> "All";
				case REDUCED -> "Reduced";
				case NONE -> "None";
			},
			v -> {
				cfg.uiAnimationMode = v != null ? v : ModConfig.UiAnimationMode.ALL;
				WaypointsClient.saveConfig();
				screen.resetNavigationIndicators();
			}
		);
		animations.withDefault(SettingsDefaults.CONFIG.uiAnimationMode);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Animations", "All enables full UI motion. Reduced stays non-disruptive and avoids motion that slows you down. None snaps UI changes.", animations);
	}

}







