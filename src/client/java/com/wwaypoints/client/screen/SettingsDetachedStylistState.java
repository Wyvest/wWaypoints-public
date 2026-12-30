package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

final class SettingsDetachedStylistState {
	private SettingsDetachedStylistState() {
	}

	static void persistSpecialStylistWaypoint(SettingsScreen screen) {
		SettingsSpecialAppearanceModel.persistSpecialStylistWaypoint(
			screen.specialStylistKind,
			screen.detachedStylistWaypoint,
			screen.specialStylistActive(),
			WaypointsClient.getConfig()
		);
	}

	static boolean supportsDeleteOnArrival(SettingsScreen screen) {
		return SettingsSpecialAppearanceModel.supportsDeleteOnArrival(screen.detachedStylistWaypoint);
	}

	static boolean deleteOnArrival(SettingsScreen screen) {
		return SettingsSpecialAppearanceModel.deleteOnArrival(screen.detachedStylistWaypoint, WaypointsClient.getConfig());
	}

	static void setDeleteOnArrival(SettingsScreen screen, boolean enabled) {
		SettingsSpecialAppearanceModel.setDeleteOnArrival(
			screen.detachedStylistWaypoint, enabled, screen.specialStylistActive(), screen.detachedStylistOnSave
		);
	}

	static void prepareConfig(SettingsScreen screen) {
		ModConfig cfg = WaypointsClient.getConfig();
		Waypoint waypoint = screen.detachedStylistWaypoint;
		if (cfg == null || waypoint == null) return;
		cfg.ensureLabelComposition();
		if (!screen.detachedStylistConfigPrepared) {
			screen.detachedOriginalDefaultComposition = LabelCompositions.deepCopy(cfg.defaultLabelComposition);
			screen.detachedOriginalGlobals = LabelGlobals.fromConfig(cfg);
			screen.detachedStylistConfigPrepared = true;
		} else {
			takeOthersChanges(screen, cfg);
		}
		loadComposerStateFromWaypoint(screen, cfg);
	}

	/** Call before an edit is saved or undone: a friend can change the waypoint while its editor is open. */
	static void takeOthersChanges(SettingsScreen screen, ModConfig cfg) {
		if (screen.detachedStylistConfigPrepared && !screen.specialStylistActive()) {
			screen.detachedStylistBase.takeOthersChanges(screen.detachedStylistWaypoint, cfg, screen.composerUndoModel);
		}
	}

	static void loadComposerStateFromWaypoint(SettingsScreen screen, ModConfig cfg) {
		Waypoint waypoint = screen.detachedStylistWaypoint;
		if (cfg == null || waypoint == null) return;
		LabelComposition comp = waypoint.hasLabelComposition()
			? waypoint.getLabelComposition()
			: LabelPresetStore.effectiveComposition(waypoint, cfg);
		if (comp == null) {
			comp = LabelCompositions.defaultComposition();
		}
		cfg.defaultLabelComposition = LabelCompositions.deepCopy(comp);
		LabelGlobals globals = waypoint.hasLabelGlobals()
			? waypoint.getLabelGlobals()
			: LabelPresetStore.effectiveGlobals(waypoint);
		if (globals == null) {
			globals = screen.detachedOriginalGlobals != null ? screen.detachedOriginalGlobals : LabelGlobals.fromConfig(cfg);
		}
		LabelGlobals.copy(globals).applyToConfig(cfg);
		screen.detachedStylistBase.remember(cfg, cfg.defaultLabelComposition);
		screen.activeLabelPreset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
	}

	static String waypointName(SettingsScreen screen) {
		Waypoint waypoint = screen.detachedStylistWaypoint;
		if (screen.specialStylistActive()) {
			ModConfig.HopliteAppearance a = SettingsSpecialAppearanceModel.appearance(screen.specialStylistKind, WaypointsClient.getConfig());
			return a != null && a.waypointName != null ? a.waypointName : "";
		}
		String name = waypoint != null ? waypoint.getName() : null;
		return name != null ? name : "";
	}

	static void setWaypointName(SettingsScreen screen, String raw) {
		Waypoint waypoint = screen.detachedStylistWaypoint;
		if (waypoint == null) return;
		String next = raw != null ? raw : "";
		if (screen.specialStylistActive()) {
			ModConfig.HopliteAppearance a = SettingsSpecialAppearanceModel.appearance(screen.specialStylistKind, WaypointsClient.getConfig());
			if (a != null) {
				a.waypointName = next;
				waypoint.setName(SettingsSpecialAppearanceModel.previewName(screen.specialStylistKind, next));
				WaypointsClient.saveConfig();
				if (screen.detachedStylistOnSave != null) {
					screen.detachedStylistOnSave.run();
				}
			}
			return;
		}
		if (!next.equals(waypoint.getName())) {
			waypoint.setName(next);
			if (!screen.specialStylistActive()) {
				WaypointsClient.saveWaypoints();
			}
			if (screen.detachedStylistOnSave != null) {
				screen.detachedStylistOnSave.run();
			}
		}
	}

	static boolean applyChangesToPreset(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		Waypoint waypoint = screen.detachedStylistWaypoint;
		if (waypoint == null || cfg == null || comp == null || !waypoint.hasSourcePresetId()) return false;
		takeOthersChanges(screen, cfg);
		LabelPreset preset = LabelPresetStore.findById(waypoint.getSourcePresetId());
		if (preset == null) return false;
		LabelComposition oldComp = LabelCompositions.deepCopy(preset.composition);
		LabelGlobals oldGlobals = LabelGlobals.copy(preset.globals);
		LabelGlobals newGlobals = LabelGlobals.fromConfig(cfg);
		LabelComposition presetComp = LabelCompositions.copyWithSourcedFieldsFrom(comp, oldComp);
		if (LabelCompositions.equals(presetComp, oldComp) && LabelGlobals.equals(newGlobals, oldGlobals)) {
			return false;
		}
		if (!LabelPresetStore.updatePreset(preset.id, presetComp, newGlobals)) {
			return false;
		}
		screen.activeLabelPreset = LabelPresetStore.findById(preset.id);
		SettingsActiveLabelPresetState.refreshPresetBackedWaypointCopies(preset.id, oldComp, presetComp, oldGlobals);
		waypoint.setSourcePresetId(preset.id);
		LabelComposition ownContent = ownContentAfterApply(presetComp, comp);
		if (ownContent != null) waypoint.setLabelComposition(ownContent);
		else waypoint.clearLabelComposition();
		waypoint.clearLabelGlobals();
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		WaypointsClient.saveWaypoints();
		if (screen.detachedStylistOnSave != null) {
			screen.detachedStylistOnSave.run();
		}
		loadComposerStateFromWaypoint(screen, cfg);
		screen.composerUndoModel.reset();
		SettingsComposerCanvasViewport.resetCanvasView(screen);
		return true;
	}

	/** The updated preset with this waypoint's own icon and text, or null when it has none of its own. */
	static LabelComposition ownContentAfterApply(LabelComposition presetComposition, LabelComposition edited) {
		LabelComposition own = LabelCompositions.copyWithSourcedFieldsFrom(presetComposition, edited);
		return LabelCompositions.equals(own, presetComposition) ? null : own;
	}

	static boolean restoreElementFromPreset(SettingsScreen screen, ModConfig cfg, LabelComposition comp, String kind) {
		Waypoint waypoint = screen.detachedStylistWaypoint;
		if (waypoint == null || comp == null || kind == null) return false;
		LabelComposition presetComp;
		HopliteAppearanceScreen.Kind specialKind = screen.detachedSpecialWaypointKind();
		if (specialKind != null) {
			presetComp = screen.specialPresetComposition(specialKind);
		} else {
			if (!waypoint.hasSourcePresetId()) return false;
			LabelPreset preset = LabelPresetStore.findById(waypoint.getSourcePresetId());
			if (preset == null || preset.composition == null) return false;
			presetComp = LabelCompositions.deepCopy(preset.composition);
		}
		switch (kind) {
			case "icon" -> comp.icon = presetComp.icon;
			case "text" -> comp.text = presetComp.text;
			case "distance" -> comp.distance = presetComp.distance;
			case "shape" -> comp.shape = presetComp.shape;
			default -> {
				return false;
			}
		}
		SettingsComposerChangeCoordinator.save(screen, cfg, comp);
		return true;
	}

	static void persistWaypointStyle(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		Waypoint waypoint = screen.detachedStylistWaypoint;
		if (waypoint == null || comp == null) return;
		waypoint.setLabelComposition(LabelCompositions.deepCopy(comp));
		waypoint.setLabelGlobals(LabelGlobals.fromConfig(cfg));
		screen.detachedStylistBase.remember(cfg, comp);
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setDisplayMode(waypoint.getDisplayMode() != null && waypoint.getDisplayMode().includesBlock() ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
		if (screen.specialStylistActive()) {
			if (screen.detachedStylistOnSave != null) {
				screen.detachedStylistOnSave.run();
			}
			return;
		}
		WaypointsClient.saveWaypoints();
		if (screen.detachedStylistOnSave != null) {
			screen.detachedStylistOnSave.run();
		}
	}

	static void restoreConfig(SettingsScreen screen) {
		if (!screen.detachedStylistConfigPrepared) return;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			cfg.defaultLabelComposition = LabelCompositions.deepCopy(screen.detachedOriginalDefaultComposition);
			if (screen.detachedOriginalGlobals != null) {
				LabelGlobals.copy(screen.detachedOriginalGlobals).applyToConfig(cfg);
			}
		}
		screen.detachedStylistConfigPrepared = false;
	}
}







