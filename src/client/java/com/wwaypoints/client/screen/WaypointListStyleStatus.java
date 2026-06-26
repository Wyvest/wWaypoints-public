package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointLabelPresetService;
import com.wwaypoints.client.label.preset.LabelPreset;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

final class WaypointListStyleStatus {
	private WaypointListStyleStatus() {
	}

	static LabelPreset currentSourcePreset(
		List<Waypoint> bulkSelection,
		Object bulkCollection,
		Waypoint selected,
		ModConfig.TypeDefaults defaults,
		boolean createDraftActive,
		Function<Waypoint, String> effectiveSourcePresetId
	) {
		return WaypointLabelPresetService.currentSourcePreset(
			bulkSelection != null && !bulkSelection.isEmpty() && bulkCollection != null ? bulkSelection : null,
			selected,
			defaults,
			createDraftActive,
			effectiveSourcePresetId
		);
	}

	static String effectiveSourcePresetId(
		Waypoint waypoint,
		Function<Waypoint.Type, ModConfig.TypeDefaults> defaultsForType,
		Predicate<Waypoint> autoPick
	) {
		return WaypointLabelPresetService.effectiveSourcePresetId(waypoint, defaultsForType, autoPick);
	}

	static String dropdownText(LabelPreset preset, String currentStatus) {
		if (preset == null) {
			return currentStatus;
		}
		return WaypointListRules.presetName(preset);
	}

	static String waypointStyleStatus(
		String bulkStatus,
		Waypoint waypoint,
		LabelPreset currentSourcePreset,
		Predicate<Waypoint> autoPick
	) {
		if (bulkStatus != null) {
			return bulkStatus;
		}
		return WaypointLabelPresetService.waypointStyleStatus(waypoint, currentSourcePreset, autoPick);
	}

	static String bulkWaypointStyleStatus(
		List<Waypoint> bulkSelection,
		Object bulkCollection,
		boolean supportsLabels,
		Function<Waypoint, String> effectiveSourcePresetId,
		Predicate<Waypoint> autoPick
	) {
		return WaypointLabelPresetService.bulkWaypointStyleStatus(
			bulkCollection != null ? bulkSelection : null,
			supportsLabels,
			effectiveSourcePresetId,
			autoPick
		);
	}

	static String specialPresetLabel(Waypoint waypoint, Predicate<Waypoint> autoPick) {
		return WaypointLabelPresetService.specialPresetLabel(waypoint, autoPick);
	}
}







