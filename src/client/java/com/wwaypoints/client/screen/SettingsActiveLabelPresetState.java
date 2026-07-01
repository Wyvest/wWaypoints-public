package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

final class SettingsActiveLabelPresetState {
	private SettingsActiveLabelPresetState() {
	}

	static void syncIntoConfig(SettingsScreen screen) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) return;
		LabelPresetStore.ensureLoaded();
		String activePresetId = LabelPresetStore.validPresetIdOrDefault(cfg.activeLabelPresetId);
		LabelPreset preset = activePresetId != null && !activePresetId.isBlank() ? LabelPresetStore.findById(activePresetId) : null;
		if (preset != null) {
			cfg.activeLabelPresetId = preset.id;
		}
		screen.activeLabelPreset = preset;
		if (preset != null) {
			if (preset.composition != null) {
				cfg.defaultLabelComposition = LabelCompositions.deepCopy(preset.composition);
			}
			if (preset.globals != null) {
				LabelGlobals.copy(preset.globals).applyToConfig(cfg);
			}
		}
	}

	static boolean resetActiveLabelPreset(SettingsScreen screen, ModConfig cfg) {
		if (cfg == null) return false;
		LabelPreset preset = screen.activeLabelPreset;
		if (preset == null && cfg.activeLabelPresetId != null && !cfg.activeLabelPresetId.isBlank()) {
			preset = LabelPresetStore.findById(cfg.activeLabelPresetId);
		}
		if (preset == null) return false;

		LabelComposition oldComp = LabelCompositions.deepCopy(preset.composition);
		LabelGlobals oldGlobals = LabelGlobals.copy(preset.globals);
		LabelComposition sourceComp = LabelPresetStore.originCompositionForPreset(preset);
		LabelGlobals sourceGlobals = LabelPresetStore.originGlobalsForPreset(preset);
		if (sourceComp == null && sourceGlobals == null) return false;

		LabelPresetStore.resetPresetToOrigin(preset.id);
		preset = LabelPresetStore.findById(preset.id);
		screen.activeLabelPreset = preset;
		if (sourceComp != null) {
			cfg.defaultLabelComposition = LabelCompositions.deepCopy(sourceComp);
		}
		if (sourceGlobals != null) {
			LabelGlobals.copy(sourceGlobals).applyToConfig(cfg);
		}
		if (preset != null) {
			cfg.activeLabelPresetId = preset.id;
			refreshPresetBackedWaypointCopies(preset.id, oldComp, preset.composition, oldGlobals);
		}
		SettingsComposerCanvasViewport.resetCanvasView(screen);
		SettingsStylistPreviewColorController.saveAfterStylistChange(screen);
		return true;
	}

	static void onPresetLibraryClosed(SettingsScreen screen) {
		LabelPresetStore.ensureLoaded();
		if (screen.detachedStylistActive()) {
			Waypoint waypoint = screen.detachedStylistWaypoint;
			screen.activeLabelPreset = waypoint != null && waypoint.hasSourcePresetId()
				? LabelPresetStore.findById(waypoint.getSourcePresetId())
				: screen.activeLabelPreset;
			return;
		}
		syncIntoConfig(screen);
	}

	static void openPresetForEditing(SettingsScreen screen, String presetId) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null && presetId != null && !presetId.isBlank()) {
			cfg.activeLabelPresetId = presetId;
			WaypointsClient.saveConfig();
		}
		screen.forceComposerStylist = true;
		screen.stylistOpenAnimStartMs = System.currentTimeMillis();
		screen.page = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
		screen.contentScroll = 0;
		screen.init();
	}

	static void switchActivePresetForEditing(SettingsScreen screen, String presetId) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (screen == null || cfg == null || presetId == null || presetId.isBlank()) return;
		LabelPresetStore.ensureLoaded();
		LabelPreset preset = LabelPresetStore.findById(presetId);
		if (preset == null) return;

		SettingsStylistPreviewColorController.maybeSavePreviewColor(screen, true);
		cfg.activeLabelPresetId = preset.id;
		screen.activeLabelPreset = preset;
		if (preset.composition != null) {
			cfg.defaultLabelComposition = LabelCompositions.deepCopy(preset.composition);
		}
		if (preset.globals != null) {
			LabelGlobals.copy(preset.globals).applyToConfig(cfg);
		}
		WaypointsClient.saveConfig();

		resetComposerStateForPresetSwitch(screen);
		screen.forceComposerStylist = true;
		screen.page = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
		screen.lastPage = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
		screen.contentScroll = 0;
		screen.init();
	}

	private static void resetComposerStateForPresetSwitch(SettingsScreen screen) {
		UiDropdown.closeAnyMenu();
		SettingsComposerContextMenu.closeImmediate(screen);
		screen.composerPresetRenameActive = false;
		screen.composerPresetRenameBox = null;
		screen.composerSelection.clear();
		screen.composerSelectedKind = "";
		screen.composerSelectionNeedsInitOnRelease = false;
		screen.composerUndoModel.reset();
		screen.composerPropsScroll = 0.0;
		screen.composerPropsActiveDisclosureKey = null;
		screen.composerDisclosureStates.clear();
		screen.composerShapeUniformScaleByKind.clear();
		screen.composerPreviewColorPickerOpen = false;
		screen.composerColorPreviewAnimExpanding = false;
		screen.composerDragActive = false;
		screen.composerResizeActive = false;
		screen.composerResizeHandleIdx = -1;
		screen.composerMarqueeActive = false;
		screen.composerMarqueeBaseline.clear();
		screen.composerLayerDragActive = false;
		screen.composerLayerDragKind = "";
		screen.composerPanActive = false;
		screen.composerLabelHeightDragActive = false;
		screen.stylistHsvDragSv = false;
		screen.stylistHsvDragHue = false;
	}

	static LabelGlobals currentLabelGlobalsSnapshot(ModConfig cfg) {
		return LabelGlobals.fromConfig(cfg);
	}

	static void persistActiveLabelPreset(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		if (cfg == null || comp == null) return;
		LabelPreset preset = screen.activeLabelPreset;
		if (preset == null && cfg.activeLabelPresetId != null && !cfg.activeLabelPresetId.isBlank()) {
			preset = LabelPresetStore.findById(cfg.activeLabelPresetId);
		}
		if (preset != null) {
			LabelComposition oldComp = LabelCompositions.deepCopy(preset.composition);
			LabelGlobals oldGlobals = LabelGlobals.copy(preset.globals);
			LabelPresetStore.updatePreset(preset.id, comp, currentLabelGlobalsSnapshot(cfg));
			screen.activeLabelPreset = LabelPresetStore.findById(preset.id);
			refreshPresetBackedWaypointCopies(preset.id, oldComp, comp, oldGlobals);
		}
	}

	static void refreshPresetBackedWaypointCopies(String presetId, LabelComposition oldComp, LabelComposition newComp, LabelGlobals oldGlobals) {
		if (presetId == null || WaypointsClient.waypointManager == null) return;
		boolean changed = false;
		for (Waypoint wp : WaypointsClient.waypointManager.getInternal()) {
			if (wp == null || !presetId.equals(wp.getSourcePresetId())) continue;
			LabelComposition wpComp = wp.hasLabelComposition() ? wp.getLabelComposition() : oldComp;
			if (LabelCompositions.equalsIgnoringSourcedFields(wpComp, oldComp)) {
				wp.setLabelComposition(LabelCompositions.copyWithSourcedFieldsFrom(newComp, wpComp));
				changed = true;
			}
			if (wp.hasLabelGlobals() && LabelGlobals.equals(wp.getLabelGlobals(), oldGlobals)) {
				wp.clearLabelGlobals();
				changed = true;
			}
		}
		if (changed) WaypointsClient.saveWaypoints();
	}
}







