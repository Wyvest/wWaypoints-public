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

	public static String iconIdAfterSourceChange(
		IconElement.Source previousSource,
		IconElement.Source nextSource,
		String currentIconId,
		String defaultBlockIconId,
		Predicate<String> defaultIconPredicate
	) {
		if (nextSource != IconElement.Source.BLOCK) {
			return currentIconId;
		}
		boolean wasBlock = previousSource == IconElement.Source.BLOCK;
		boolean defaultIcon = currentIconId == null
			|| currentIconId.isBlank()
			|| (defaultIconPredicate != null && defaultIconPredicate.test(currentIconId));
		return (!wasBlock || defaultIcon) ? defaultBlockIconId : currentIconId;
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

	public static List<String> defaultBlockPreviewIconIds(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Waypoint singleTarget,
		Function<Waypoint, String> worldIconResolver,
		Function<Waypoint, String> rememberedIconResolver,
		String fallbackIconId
	) {
		ArrayList<String> ids = new ArrayList<>();
		if (bulkEditing && bulkSelection != null && !bulkSelection.isEmpty()) {
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				addUniqueNonBlank(ids, worldIconResolver != null ? worldIconResolver.apply(waypoint) : null);
			}
		} else {
			addUniqueNonBlank(ids, worldIconResolver != null ? worldIconResolver.apply(singleTarget) : null);
		}
		if (ids.isEmpty()) {
			if (bulkEditing && bulkSelection != null && !bulkSelection.isEmpty()) {
				for (Waypoint waypoint : bulkSelection) {
					addUniqueNonBlank(ids, rememberedIconResolver != null ? rememberedIconResolver.apply(waypoint) : null);
				}
			} else {
				addUniqueNonBlank(ids, rememberedIconResolver != null ? rememberedIconResolver.apply(singleTarget) : null);
			}
		}
		if (ids.isEmpty()) {
			ids.add(fallbackIconId);
		}
		return ids;
	}

	public static String currentBlockIconId(
		String dropdownValue,
		String multipleDropdownId,
		String defaultDropdownId,
		String mixedBulkPreviewIconId,
		String defaultPreviewIconId,
		String worldBlockIconId,
		IconElement icon,
		String rememberedIconId,
		String fallbackIconId,
		Predicate<String> defaultIconPredicate
	) {
		if (multipleDropdownId.equals(dropdownValue)) {
			return mixedBulkPreviewIconId;
		}
		if (defaultDropdownId.equals(dropdownValue)) {
			return defaultPreviewIconId;
		}
		String iconId = icon != null ? icon.iconId : null;
		boolean defaultIcon = defaultIconPredicate != null && defaultIconPredicate.test(iconId);
		if (worldBlockIconId != null && !worldBlockIconId.isBlank() && (icon == null || iconId == null || iconId.isBlank() || defaultIcon)) {
			return worldBlockIconId;
		}
		if (icon != null && defaultIcon) {
			return rememberedIconId != null && !rememberedIconId.isBlank() ? rememberedIconId : fallbackIconId;
		}
		if (iconId != null && !iconId.isBlank()) {
			return iconId;
		}
		return rememberedIconId != null && !rememberedIconId.isBlank() ? rememberedIconId : fallbackIconId;
	}

	private static void addUniqueNonBlank(List<String> values, String value) {
		if (value != null && !value.isBlank() && !values.contains(value)) {
			values.add(value);
		}
	}
}
