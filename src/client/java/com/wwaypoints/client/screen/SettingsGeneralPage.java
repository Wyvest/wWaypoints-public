package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

final class SettingsGeneralPage {
	private SettingsGeneralPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = SettingsContentRows.addHeader(screen, startY, "General");
		ModConfig cfg = WaypointsClient.getConfig();
		y += 6;
		y = addZoomWithFovRow(screen, y, btnH, rowGap, cfg);
		y = addDeathWaypointsRow(screen, y, btnH, rowGap, cfg);
		y += 6;
		y = addSortOrderRow(screen, y, btnH, rowGap, cfg);
		y += 10;
		y = addGeneralUiRows(screen, y, btnH, rowGap, cfg);
		y += 10;
		y = addGeneralDefaultsRows(screen, y, btnH, rowGap, cfg);
		y += 10;
		addGeneralAdvancedRows(screen, y, btnH, rowGap, cfg);
	}

	private static int addZoomWithFovRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		String zoomLabel = Component.translatable("wwaypoints.setting.zoom_with_fov").getString();
		String zoomDesc = Component.translatable("wwaypoints.setting.zoom_with_fov.tip").getString();
		return SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, zoomLabel, zoomDesc, () -> cfg.ignoreFov, v -> {
			cfg.ignoreFov = v;
			if (cfg.ignoreFov) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null && mc.options != null) {
					cfg.ignoreFovBaselineDeg = ((Integer)mc.options.fov().get()).intValue();
				}
			}
			WaypointsClient.saveConfig();
		}, true);
	}

	private static int addDeathWaypointsRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		return SettingsContentRows.addToggleRowWithButton(screen, 
			y, btnH, rowGap, "Death waypoints", "Create a temporary waypoint at your death location.", () -> cfg.deathWaypoints, v -> {
				boolean prev = cfg.deathWaypoints;
				cfg.deathWaypoints = v;
				WaypointsClient.saveConfig();
				if (prev != v) {
					WaypointsClient.syncDeathWaypointsHiddenStateAfterToggle(v);
				}
			}, true, "Configure", () -> screen.openSpecialLabelStylist(HopliteAppearanceScreen.Kind.DEATH)
		);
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
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Sort order", "Applies on new waypoints and when opening the Waypoints menu.", sortOrder);
	}

	private static int addGeneralUiRows(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		y = SettingsContentRows.addHeader(screen, y, "UI");
		int selectedScale = net.minecraft.util.Mth.clamp(Math.round(cfg.waypointMenuGuiScale), 1, 3);
		UiDropdown<Integer> menuScale = new UiDropdown<>(
			0,
			0,
			10,
			btnH,
			List.of(1, 2, 3),
			selectedScale,
			v -> v != null && v == 1 ? "Small" : v != null && v == 3 ? "Large" : "Medium",
			v -> {
				SettingsScaleAnimation.applyUiScaleChangeAnimated(screen, cfg, v != null ? v : 2);
			}
		);
		y = SettingsContentRows.addSettingRow(screen, 
			y,
			btnH,
			rowGap,
			"UI Scale",
			"Pixel-snapped menu size. Medium is the default.",
			menuScale
		);
		y += 6;
		AbstractSliderButton darkness = new PercentSlider(0, 0, 10, btnH, () -> cfg.menuBackgroundDarknessPercent, v -> {
			cfg.menuBackgroundDarknessPercent = UiConfigValues.percent(v);
			WaypointsClient.saveConfig();
		}, v -> Component.literal(v + "%"), 50);
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Menu background darkness", "How dark the backdrop around menus is.", darkness);
		return addAnimationsRow(screen, y, btnH, rowGap, cfg);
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
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Animations", "All enables full UI motion. Reduced stays non-disruptive and avoids motion that slows you down. None snaps UI changes.", animations);
	}

	private static int addGeneralDefaultsRows(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		if (cfg.defaultsMode != ModConfig.DefaultsMode.UNIFIED) {
			cfg.defaultsMode = ModConfig.DefaultsMode.UNIFIED;
			cfg.clumpDefaults.copyFrom(cfg.singleWaypointDefaults);
			cfg.groupDefaults.copyFrom(cfg.singleWaypointDefaults);
			WaypointsClient.saveConfig();
		}
		return SettingsDefaultsPage.buildCompactSection(screen, y, btnH, rowGap, "Defaults", cfg.singleWaypointDefaults, false);
	}

	private static int addGeneralAdvancedRows(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg) {
		y = SettingsContentRows.addHeader(screen, y, "Advanced");
		return SettingsContentRows.addToggleRow(screen, 
			y,
			btnH,
			rowGap,
			"Target ignores foliage",
			"When ON, sneak targeting ignores short/tall grass, flowers, etc.",
			() -> cfg.targetIgnoresFoliage == null || cfg.targetIgnoresFoliage,
			v -> {
				cfg.targetIgnoresFoliage = v;
				WaypointsClient.saveConfig();
			},
			true
		);
	}
}







