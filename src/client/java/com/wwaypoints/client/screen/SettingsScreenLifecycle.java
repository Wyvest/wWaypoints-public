package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.gui.screens.Screen;

/** Construction, close, and frame-mode transitions for settings screen variants. */
final class SettingsScreenLifecycle {
	private SettingsScreenLifecycle() {}

	static SettingsScreen labelPresetStylist(Screen parent, String presetId) {
		ModConfig config = WaypointsClient.getConfig();
		if (config != null && presetId != null && !presetId.isBlank()) {
			config.activeLabelPresetId = presetId;
			WaypointsClient.saveConfig();
		}
		SettingsScreen screen = stylist(parent);
		screen.forceComposerStylist = true;
		return screen;
	}

	static SettingsScreen waypointLabelStylist(Screen parent, Waypoint waypoint, Runnable onSave) {
		SettingsScreen screen = stylist(parent);
		screen.detachedStylistWaypoint = waypoint;
		screen.detachedStylistOnSave = onSave;
		return screen;
	}

	static SettingsScreen specialLabelStylist(Screen parent, HopliteAppearanceScreen.Kind kind) {
		SettingsScreen screen = stylist(parent);
		screen.specialStylistKind = kind != null ? kind : HopliteAppearanceScreen.Kind.SUPPLY_DROP;
		screen.detachedStylistWaypoint = SettingsSpecialAppearanceModel.createPreviewWaypoint(
			screen.specialStylistKind,
			SettingsSpecialAppearanceModel.appearance(screen.specialStylistKind, WaypointsClient.getConfig())
		);
		screen.detachedStylistOnSave = screen::persistSpecialStylistWaypointFromLifecycle;
		return screen;
	}

	private static SettingsScreen stylist(Screen parent) {
		SettingsScreen screen = new SettingsScreen(parent);
		screen.page = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
		screen.lastPage = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
		screen.stylistOpenAnimStartMs = System.currentTimeMillis();
		return screen;
	}

	static SettingsScreen reopen(SettingsScreen source) {
		SettingsScreen screen = new SettingsScreen(source.parent);
		screen.page = source.page;
		screen.developerPage = source.developerPage;
		screen.lastPage = source.lastPage;
		screen.importSubTab = source.importSubTab;
		screen.windowedMode = source.windowedMode;
		screen.forceComposerStylist = source.forceComposerStylist;
		screen.detachedStylistWaypoint = source.detachedStylistWaypoint;
		screen.detachedStylistOnSave = source.detachedStylistOnSave;
		screen.specialStylistKind = source.specialStylistKind;
		return screen;
	}

	static void close(SettingsScreen screen) {
		SettingsSearchInteractionCoordinator.resetPointerCursor(screen);
		ModConfig config = WaypointsClient.getConfig();
		if (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
			&& !SettingsPageRouter.showingEmbeddedPresetLibrary(screen)
			&& config != null && config.defaultLabelComposition != null && config.labelStylistCenterWhenDone) {
			if (SettingsComposerTransformModel.centerCompositionBounds(
				config.defaultLabelComposition,
				() -> screen.composerLayout(config, config.defaultLabelComposition), true, true,
				() -> SettingsComposerCanvasViewport.computeElementRects(screen, config, config.defaultLabelComposition))) {
				SettingsComposerChangeCoordinator.save(screen, config, config.defaultLabelComposition);
			}
		}
		if (screen.detachedStylistActive()) {
			SettingsStylistPreviewColorController.maybeSavePreviewColor(screen, true);
			screen.restoreDetachedStylistConfig();
			screen.detachedStylistWaypoint = null;
		}
		if (screen.minecraftClient() != null) {
			screen.minecraftClient().setScreen(screen.parent);
			if (screen.parent == null) WaypointsClient.scheduleWaylandCursorRegrab(screen.minecraftClient());
		}
	}

	static void toggleWindowedMode(SettingsScreen screen) {
		screen.animFromLeft = screen.frameLeft; screen.animFromTop = screen.frameTop;
		screen.animFromRight = screen.frameRight; screen.animFromBottom = screen.frameBottom;
		SettingsScreen.windowedMode = !SettingsScreen.windowedMode;
		screen.modeAnimActive = true;
		screen.reinitializeFromLifecycle();
		screen.modeAnimStartMs = System.currentTimeMillis();
		screen.sidebarIndicator.reset(); screen.primaryTabIndicator.reset(); screen.secondaryTabIndicator.reset();
	}
}
