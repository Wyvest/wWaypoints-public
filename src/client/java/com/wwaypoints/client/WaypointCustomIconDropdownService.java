package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class WaypointCustomIconDropdownService {
	private WaypointCustomIconDropdownService() {
	}

	public static List<String> pinnedCustomIconValues(
		String multipleDropdownId,
		String selectedIcon,
		List<String> availableIcons,
		List<String> pinnedIcons
	) {
		ArrayList<String> values = new ArrayList<>();
		if (multipleDropdownId.equals(selectedIcon)) {
			values.add(multipleDropdownId);
		} else if (selectedIcon != null && !selectedIcon.isBlank()) {
			values.add(selectedIcon);
		}

		List<String> available = availableIcons != null ? availableIcons : List.of();
		boolean hasPinnedAvailable = false;
		if (pinnedIcons != null) {
			for (String raw : pinnedIcons) {
				String name = raw != null ? raw.trim() : "";
				if (name.isBlank() || !available.contains(name)) {
					continue;
				}
				hasPinnedAvailable = true;
				if (!values.contains(name)) {
					values.add(name);
				}
			}
		}
		if (!hasPinnedAvailable) {
			for (String name : available) {
				if (name != null && !name.isBlank() && !values.contains(name)) {
					values.add(name);
				}
			}
		}
		if (values.isEmpty()) {
			values.add("");
		}
		return values;
	}

	public static String customDropdownValue(String mixedBulkValue, String currentIconFile) {
		return mixedBulkValue != null ? mixedBulkValue : currentIconFile;
	}

	public static String mixedBulkDropdownValue(List<String> names, String multipleDropdownId) {
		return names != null && names.size() > 1 ? multipleDropdownId : null;
	}

	public static String rotatingNonBlankValue(List<String> values, String fallback, long nowMs) {
		if (values == null || values.isEmpty()) {
			return fallback;
		}
		ArrayList<String> names = new ArrayList<>();
		for (String value : values) {
			if (value != null && !value.isBlank()) {
				names.add(value);
			}
		}
		if (names.isEmpty()) {
			return fallback;
		}
		if (names.size() == 1) {
			return names.get(0);
		}
		long bucket = nowMs / 1000L;
		int index = Math.floorMod((int) bucket, names.size());
		return names.get(index);
	}

	public static List<String> explicitBulkCustomIconFiles(
		List<Waypoint> bulkSelection,
		Function<Waypoint, IconElement> iconResolver
	) {
		if (bulkSelection == null || bulkSelection.isEmpty()) {
			return List.of();
		}
		ArrayList<String> names = new ArrayList<>();
		boolean sawTarget = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			sawTarget = true;
			IconElement icon = iconResolver != null ? iconResolver.apply(waypoint) : null;
			String name = icon != null && icon.source == IconElement.Source.CUSTOM && icon.customIconFile != null ? icon.customIconFile.trim() : "";
			if (!names.contains(name)) {
				names.add(name);
			}
		}
		return sawTarget ? names : List.of();
	}
}
