package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

public final class WaypointIconDropdownService {
	private WaypointIconDropdownService() {
	}

	public static List<String> pinnedBlockIconValues(
		String defaultDropdownId,
		String multipleDropdownId,
		String selectedIcon,
		List<String> pinnedIcons
	) {
		ArrayList<String> values = new ArrayList<>();
		values.add(defaultDropdownId);
		if (selectedIcon != null && !selectedIcon.isBlank() && !defaultDropdownId.equals(selectedIcon) && !multipleDropdownId.equals(selectedIcon) && !values.contains(selectedIcon)) {
			values.add(selectedIcon);
		}
		if (multipleDropdownId.equals(selectedIcon)) {
			values.add(multipleDropdownId);
		}
		if (pinnedIcons != null) {
			for (String raw : pinnedIcons) {
				String id = raw != null ? raw.trim() : "";
				if (!id.isBlank() && !values.contains(id)) {
					values.add(id);
				}
			}
		}
		return values;
	}

	public static String blockDropdownValue(
		String mixedBulkValue,
		IconElement icon,
		String defaultDropdownId,
		Predicate<String> defaultIconPredicate
	) {
		if (mixedBulkValue != null) {
			return mixedBulkValue;
		}
		String iconId = icon != null ? icon.iconId : null;
		if (iconId == null || iconId.isBlank() || (defaultIconPredicate != null && defaultIconPredicate.test(iconId))) {
			return defaultDropdownId;
		}
		return iconId;
	}

	public static String resolveBlockDropdownIconId(
		String iconId,
		String multipleDropdownId,
		String defaultDropdownId,
		String mixedBulkPreviewIconId,
		String defaultPreviewIconId,
		String fallbackIconId
	) {
		if (multipleDropdownId.equals(iconId)) {
			return mixedBulkPreviewIconId;
		}
		if (defaultDropdownId.equals(iconId)) {
			return defaultPreviewIconId;
		}
		return iconId != null && !iconId.isBlank() ? iconId : fallbackIconId;
	}

	public static String mixedBulkDropdownValue(List<String> ids, String multipleDropdownId) {
		return ids != null && ids.size() > 1 ? multipleDropdownId : null;
	}

	public static String rotatingValue(List<String> values, String fallback, long nowMs) {
		if (values == null || values.isEmpty()) {
			return fallback;
		}
		if (values.size() == 1) {
			return values.get(0);
		}
		long bucket = nowMs / 1000L;
		int index = Math.floorMod((int) bucket, values.size());
		return values.get(index);
	}

	public static List<String> explicitBulkBlockIconIds(
		List<Waypoint> bulkSelection,
		Function<Waypoint, IconElement> iconResolver,
		Predicate<String> defaultIconPredicate
	) {
		if (bulkSelection == null || bulkSelection.isEmpty()) {
			return List.of();
		}
		ArrayList<String> ids = new ArrayList<>();
		boolean sawTarget = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			sawTarget = true;
			IconElement icon = iconResolver != null ? iconResolver.apply(waypoint) : null;
			String id = icon != null && icon.source == IconElement.Source.BLOCK ? icon.iconId : null;
			if (id == null || id.isBlank() || (defaultIconPredicate != null && defaultIconPredicate.test(id))) {
				return List.of();
			}
			if (!ids.contains(id)) {
				ids.add(id);
			}
		}
		return sawTarget ? ids : List.of();
	}
}
