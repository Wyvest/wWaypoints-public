package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;

import java.util.Locale;

final class WaypointIconPreviewModel {
	private WaypointIconPreviewModel() {
	}

	static String blockIconId(Waypoint waypoint, IconElement icon, String worldBlock, String rememberedBlock, String defaultBlockIconId) {
		if (waypoint == null) {
			return defaultBlockIconId;
		}
		String iconId = icon != null ? icon.iconId : null;
		if (iconId == null || iconId.isBlank() || WaypointListRules.isDefaultIconId(iconId)) {
			if (worldBlock != null && !worldBlock.isBlank()) {
				return worldBlock;
			}
			if (rememberedBlock != null && !rememberedBlock.isBlank()) {
				return rememberedBlock;
			}
			return defaultBlockIconId;
		}
		return iconId != null && !iconId.isBlank() ? iconId : defaultBlockIconId;
	}

	static String initialText(Waypoint bulkWaypoint, Waypoint waypoint, String name) {
		if (bulkWaypoint != null) {
			return WaypointListRules.initialFor(bulkWaypoint);
		}
		if (waypoint != null) {
			return WaypointListRules.initialFor(waypoint);
		}
		if (name == null || name.isBlank()) {
			return "W";
		}
		String trimmed = name.trim();
		return trimmed.isEmpty() ? "W" : trimmed.substring(0, 1).toUpperCase(Locale.ROOT);
	}
}







