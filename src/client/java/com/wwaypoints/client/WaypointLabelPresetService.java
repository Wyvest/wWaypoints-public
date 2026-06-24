package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

import java.util.function.Function;
import java.util.function.Predicate;
import java.util.ArrayList;
import java.util.List;

public final class WaypointLabelPresetService {
	private WaypointLabelPresetService() {
	}

	public static boolean applyDefaultLabelPreset(Waypoint waypoint, ModConfig.TypeDefaults defaults, Runnable saveConfig) {
		if (waypoint == null || defaults == null) {
			return false;
		}
		if (waypoint.getType() == Waypoint.Type.FOLDER) {
			waypoint.clearSourcePresetId();
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			return false;
		}
		String presetId = defaults.defaultLabelPresetId;
		if (LabelPresetStore.repairDefaultPresetId(defaults, LabelPresetStore.defaultPresetId(), false)) {
			presetId = defaults.defaultLabelPresetId;
			if (saveConfig != null) {
				saveConfig.run();
			}
		}
		if (presetId == null || presetId.isBlank() || LabelPresetStore.findById(presetId) == null) {
			return false;
		}
		waypoint.setSourcePresetId(presetId);
		LabelPreset preset = LabelPresetStore.findById(presetId);
		waypoint.setLabelComposition(preset != null ? LabelCompositions.deepCopy(preset.composition) : null);
		waypoint.clearLabelGlobals();
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setDisplayMode(Waypoint.DisplayMode.BOTH);
		return true;
	}

	public static String effectiveSourcePresetId(
		Waypoint waypoint,
		Function<Waypoint.Type, ModConfig.TypeDefaults> defaultsForType,
		Predicate<Waypoint> extraAutoPickDetector
	) {
		if (waypoint == null) return null;
		if (waypoint.getType() == Waypoint.Type.FOLDER
			|| waypoint.isDeathWaypoint()
			|| waypoint.isAutoSupplyDrop()
			|| waypoint.isAutoPickWaypoint()
			|| (extraAutoPickDetector != null && extraAutoPickDetector.test(waypoint))) {
			return null;
		}
		if (waypoint.hasSourcePresetId()) {
			String id = waypoint.getSourcePresetId();
			if (LabelPresetStore.findById(id) != null) return id;
		}
		ModConfig.TypeDefaults defaults = defaultsForType != null ? defaultsForType.apply(waypoint.getType()) : null;
		if (defaults != null && defaults.defaultLabelPresetId != null && !defaults.defaultLabelPresetId.isBlank()) {
			if (LabelPresetStore.findById(defaults.defaultLabelPresetId) != null) {
				return defaults.defaultLabelPresetId;
			}
		}
		String fallback = LabelPresetStore.defaultPresetId();
		if (fallback != null && !fallback.isBlank()) return fallback;
		return null;
	}

	public static List<LabelPreset> visibleLabelPresetChoices() {
		LabelPresetStore.ensureLoaded();
		ArrayList<LabelPreset> choices = new ArrayList<>();
		for (LabelPreset preset : LabelPresetStore.visiblePresets()) {
			addPresetChoiceIfValid(choices, preset);
		}
		return choices;
	}

	static void addPresetChoiceIfValid(List<LabelPreset> choices, LabelPreset preset) {
		if (choices == null || preset == null || preset.id == null || preset.id.isBlank()) {
			return;
		}
		String name = preset.name != null ? preset.name.trim() : "";
		if ("Multiple presets".equalsIgnoreCase(name)) {
			return;
		}
		for (LabelPreset existing : choices) {
			if (existing != null && preset.id.equals(existing.id)) {
				return;
			}
		}
		choices.add(preset);
	}

	public static LabelPreset currentSourcePreset(
		List<Waypoint> bulkSelection,
		Waypoint selected,
		ModConfig.TypeDefaults defaults,
		boolean updateDefaults,
		Function<Waypoint, String> effectiveSourcePresetId
	) {
		LabelPresetStore.ensureLoaded();
		String presetId = null;
		if (bulkSelection != null && !bulkSelection.isEmpty()) {
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) return null;
				String id = effectiveSourcePresetId != null ? effectiveSourcePresetId.apply(waypoint) : null;
				if (id == null) return null;
				if (presetId == null) presetId = id;
				else if (!presetId.equals(id)) return null;
			}
		} else if (selected != null) {
			presetId = effectiveSourcePresetId != null ? effectiveSourcePresetId.apply(selected) : null;
		} else {
			if (defaults != null && defaults.defaultLabelPresetId != null && !defaults.defaultLabelPresetId.isBlank()) {
				presetId = defaults.defaultLabelPresetId;
			}
			if (presetId == null || presetId.isBlank() || LabelPresetStore.findById(presetId) == null) {
				presetId = LabelPresetStore.defaultPresetId();
				if (updateDefaults && defaults != null) {
					defaults.defaultLabelPresetId = presetId;
				}
			}
		}
		return presetId != null ? LabelPresetStore.findById(presetId) : null;
	}
}
