package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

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
}
