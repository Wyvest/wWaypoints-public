package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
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
		applyPresetBlockProperties(waypoint, preset);
		waypoint.setDisplayMode(preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
		return true;
	}

	public static void applyPresetBlockProperties(Waypoint waypoint, LabelPreset preset) {
		if (waypoint == null || preset == null) {
			return;
		}
		waypoint.setRenderThroughWallsOverride(preset.blockThroughWalls);
		if (preset.outlineOpacityPercent >= 0) {
			waypoint.setOutlineOpacityPercentOverride(preset.outlineOpacityPercent);
		} else {
			waypoint.clearOutlineOpacityPercentOverride();
		}
		if (preset.fillOpacityPercent >= 0) {
			waypoint.setFillOpacityPercentOverride(preset.fillOpacityPercent);
		} else {
			waypoint.clearFillOpacityPercentOverride();
		}
		if (preset.outlineThickness != null && Float.isFinite(preset.outlineThickness)) {
			waypoint.setOutlineThicknessOverride(preset.outlineThickness);
		} else {
			waypoint.clearOutlineThicknessOverride();
		}
	}

	public static void applyPresetBlockPropertiesToDefaults(ModConfig.TypeDefaults defaults, LabelPreset preset) {
		if (defaults == null || preset == null) {
			return;
		}
		defaults.displayMode = preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY;
		defaults.blockThroughWalls = preset.blockThroughWalls;
		defaults.outlineOpacityPercent = preset.outlineOpacityPercent;
		defaults.fillOpacityPercent = preset.fillOpacityPercent;
		defaults.outlineThickness = preset.outlineThickness != null && Float.isFinite(preset.outlineThickness)
			? preset.outlineThickness
			: null;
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

	public static String waypointStyleStatus(Waypoint waypoint, LabelPreset preset, Predicate<Waypoint> extraAutoPickDetector) {
		String special = specialPresetLabel(waypoint, extraAutoPickDetector);
		if (special != null) {
			return special;
		}
		String name = preset != null ? presetName(preset) : "(no preset)";
		return LabelPresetStore.waypointHasDisplayCustomStyle(waypoint, preset) ? name + " [Customized]" : name;
	}

	public static String bulkWaypointStyleStatus(
		List<Waypoint> bulkSelection,
		boolean labelsSupported,
		Function<Waypoint, String> effectiveSourcePresetId,
		Predicate<Waypoint> extraAutoPickDetector
	) {
		if (bulkSelection == null || bulkSelection.isEmpty() || !labelsSupported) {
			return null;
		}
		String sharedKey = null;
		LabelPreset sharedPreset = null;
		String sharedSpecial = null;
		boolean mixed = false;
		boolean customized = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			String key;
			LabelPreset preset = null;
			String special = specialPresetLabel(waypoint, extraAutoPickDetector);
			if (special != null) {
				key = "special:" + special;
			} else {
				String presetId = effectiveSourcePresetId != null ? effectiveSourcePresetId.apply(waypoint) : null;
				preset = presetId != null ? LabelPresetStore.findById(presetId) : null;
				key = preset != null && preset.id != null ? "preset:" + preset.id : "none";
				key += LabelPresetStore.waypointHasDisplayCustomStyle(waypoint, preset) ? ":customized" : ":preset";
			}
			if (sharedKey == null) {
				sharedKey = key;
				sharedPreset = preset;
				sharedSpecial = special;
			} else if (!sharedKey.equals(key)) {
				mixed = true;
			}
			if (special == null && LabelPresetStore.waypointHasDisplayCustomStyle(waypoint, preset)) {
				customized = true;
			}
		}
		if (sharedKey == null) {
			return null;
		}
		if (mixed) {
			return "Multiple presets";
		}
		if (sharedSpecial != null) {
			return sharedSpecial;
		}
		String name = sharedPreset != null ? presetName(sharedPreset) : "(no preset)";
		return customized ? name + " [Customized]" : name;
	}

	public static String specialPresetLabel(Waypoint waypoint, Predicate<Waypoint> extraAutoPickDetector) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) return null;
		if (waypoint.isDeathWaypoint()) return "Death";
		if (waypoint.isAutoSupplyDrop()) return "Supply Drop";
		if (waypoint.isAutoPickWaypoint() || (extraAutoPickDetector != null && extraAutoPickDetector.test(waypoint))) return "Autopick";
		return null;
	}

	public static boolean draftLabelDiffersFromPreset(
		boolean draftTouched,
		LabelComposition draftComposition,
		LabelGlobals draftGlobals,
		LabelPreset preset
	) {
		if (!draftTouched) {
			return false;
		}
		if (draftComposition == null && draftGlobals == null) {
			return false;
		}
		if (preset == null) {
			return draftComposition != null || draftGlobals != null;
		}
		boolean compositionDiffers = draftComposition != null
			&& !LabelCompositions.equals(draftComposition, preset.composition);
		boolean globalsDiffers = draftGlobals != null && !LabelGlobals.equals(draftGlobals, preset.globals);
		return compositionDiffers || globalsDiffers;
	}

	public static LabelComposition effectiveStyleComposition(Waypoint waypoint, ModConfig config) {
		LabelComposition composition = LabelPresetStore.effectiveComposition(waypoint, config);
		if (composition == null && config != null) {
			config.ensureLabelComposition();
			composition = config.defaultLabelComposition;
		}
		return composition != null ? composition : LabelCompositions.defaultComposition();
	}

	public static LabelGlobals effectiveStyleGlobals(Waypoint waypoint, ModConfig config) {
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(waypoint);
		return globals != null ? globals : LabelGlobals.fromConfig(config);
	}

	public static IconElement effectiveIconElement(Waypoint waypoint, ModConfig config) {
		LabelComposition composition = effectiveStyleComposition(waypoint, config);
		return composition != null ? composition.icon : null;
	}

	public static boolean hasVisibleIconLayer(LabelComposition composition) {
		return composition != null && composition.icon != null && composition.icon.visible;
	}

	public static boolean hasVisiblePresetIconLayer(LabelPreset preset) {
		return preset != null && hasVisibleIconLayer(preset.composition);
	}

	public static IconElement.Source iconSourceOrDefault(IconElement icon) {
		return icon != null && icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
	}

	public static IconElement.Source currentQuickIconSource(IconElement waypointIcon, LabelComposition draftComposition, LabelPreset preset) {
		return iconSourceOrDefault(currentQuickIconElement(waypointIcon, draftComposition, preset));
	}

	public static IconElement currentQuickIconElement(IconElement waypointIcon, LabelComposition draftComposition, LabelPreset preset) {
		if (waypointIcon != null) {
			return waypointIcon;
		}
		IconElement draftIcon = draftComposition != null ? draftComposition.icon : null;
		if (draftIcon != null) {
			return draftIcon;
		}
		return preset != null && preset.composition != null ? preset.composition.icon : null;
	}

	public static List<IconElement.Source> bulkIconSources(List<Waypoint> bulkSelection, Function<Waypoint, IconElement> iconResolver) {
		if (bulkSelection == null || bulkSelection.isEmpty()) {
			return List.of();
		}
		ArrayList<IconElement.Source> sources = new ArrayList<>();
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			IconElement icon = iconResolver != null ? iconResolver.apply(waypoint) : null;
			IconElement.Source source = iconSourceOrDefault(icon);
			if (!sources.contains(source)) {
				sources.add(source);
			}
		}
		return sources;
	}

	public static List<Waypoint> bulkIconPreviewTargets(List<Waypoint> bulkSelection) {
		if (bulkSelection == null || bulkSelection.isEmpty()) {
			return List.of();
		}
		ArrayList<Waypoint> targets = new ArrayList<>();
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint != null && waypoint.getType() != Waypoint.Type.FOLDER) {
				targets.add(waypoint);
			}
		}
		return targets;
	}

	public static Waypoint bulkIconPreviewWaypoint(List<Waypoint> targets, long nowMs) {
		if (targets == null || targets.isEmpty()) {
			return null;
		}
		if (targets.size() == 1) {
			return targets.get(0);
		}
		long bucket = nowMs / 1000L;
		int index = Math.floorMod((int) bucket, targets.size());
		return targets.get(index);
	}

	private static String presetName(LabelPreset preset) {
		return preset != null && preset.name != null && !preset.name.isBlank() ? preset.name : "Preset";
	}
}
