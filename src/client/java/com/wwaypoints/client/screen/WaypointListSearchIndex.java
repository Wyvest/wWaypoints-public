package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Reuse formatted point labels only for the active search, without retaining waypoint or world objects. */
final class WaypointListSearchIndex {
	private Row[] rows;
	private String lastValue;

	// EditBox also reports cursor-only movement and may notify twice on setValue.
	boolean filteredText(String value) {
		return Objects.equals(lastValue, value);
	}

	void filter(WaypointManager manager, String value, Set<String> results) {
		lastValue = value;
		String query = WaypointListRules.currentSearchQuery(value).toLowerCase(Locale.ROOT);
		List<Waypoint> points = manager.getWaypoints();
		results.clear();
		if (query.isBlank()) {
			rows = null;
			for (Waypoint point : points) results.add(point.getId());
			return;
		}

		String normalized = WaypointListRules.normalizeSearchText(query);
		boolean compactCoordinates = query.indexOf(',') >= 0;
		if (rows == null || rows.length != points.size()) rows = new Row[points.size()];
		for (int i = 0; i < points.size(); i++) {
			Waypoint point = points.get(i);
			if (point.getType() != Waypoint.Type.NORMAL) {
				// Unnamed clumps can be renumbered after a different row changes.
				rows[i] = null;
				if (WaypointListRules.waypointMatchesSearchQuery(point, query, normalized,
					WaypointListFormat.waypointLabel(point, manager))) results.add(point.getId());
				continue;
			}
			Row row = rows[i];
			if (row == null || !row.isCurrent(point)) rows[i] = row = new Row(point);
			if (row.matches(point, query, normalized, compactCoordinates)) results.add(point.getId());
		}
	}

	private static final class Row {
		private final String name;
		private final int x, y, z;
		private final boolean dynamic;
		private final double offset;
		private final String label;
		private String normalized;
		private String compact;

		Row(Waypoint point) {
			name = point.getName();
			x = point.getX();
			y = point.getY();
			z = point.getZ();
			dynamic = point.isDynamicY();
			offset = point.getDynamicYOffset();
			// A normal label contains the entire trimmed name and all three coordinates.
			label = WaypointListFormat.waypointLabel(point, null).toLowerCase(Locale.ROOT);
		}

		boolean isCurrent(Waypoint point) {
			return x == point.getX() && y == point.getY() && z == point.getZ()
				&& dynamic == point.isDynamicY() && Double.compare(offset, point.getDynamicYOffset()) == 0
				&& Objects.equals(name, point.getName());
		}

		boolean matches(Waypoint point, String query, String normalizedQuery, boolean compactCoordinates) {
			if (label.contains(query)) return true;
			// Removing separators cannot introduce a missing single ASCII character.
			if (query.length() == 1 && query.charAt(0) < 128) return false;
			if (!normalizedQuery.isEmpty()) {
				if (normalized == null) normalized = WaypointListRules.normalizeSearchText(label);
				if (normalized.contains(normalizedQuery)) return true;
			}
			if (!compactCoordinates) return false;
			if (compact == null) compact = WaypointListFormat.coordinates(point, ",").toLowerCase(Locale.ROOT);
			return compact.contains(query);
		}
	}
}
