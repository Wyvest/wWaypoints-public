package com.wwaypoints.client;

import com.wwaypoints.wWaypointsClient;

import java.util.ArrayList;
import java.util.List;

public final class WwTags {
	public static final String PREFIX_BUILTIN = "builtin:";

	public static final String BUILTIN_CLUMPS = PREFIX_BUILTIN + "clumps";
	public static final String BUILTIN_NORMAL_WAYPOINTS = PREFIX_BUILTIN + "normal-waypoints";
	public static final String BUILTIN_LABEL_ONLY = PREFIX_BUILTIN + "label-only";
	public static final String BUILTIN_BLOCK_ONLY = PREFIX_BUILTIN + "block-only";
	public static final String BUILTIN_HIDDEN = PREFIX_BUILTIN + "hidden";
	public static final String BUILTIN_DEATH_WAYPOINTS = PREFIX_BUILTIN + "death-waypoints";
	public static final String BUILTIN_HOPLITE_AUTO_PICK = PREFIX_BUILTIN + "hoplite-auto-pick";
	public static final String BUILTIN_HOPLITE_SUPPLY_DROP = PREFIX_BUILTIN + "hoplite-supply-drop";

	public static final List<String> BUILTIN_TAG_IDS = List.of(
		BUILTIN_NORMAL_WAYPOINTS,
		BUILTIN_CLUMPS,
		BUILTIN_LABEL_ONLY,
		BUILTIN_BLOCK_ONLY,
		BUILTIN_HIDDEN,
		BUILTIN_DEATH_WAYPOINTS,
		BUILTIN_HOPLITE_AUTO_PICK,
		BUILTIN_HOPLITE_SUPPLY_DROP
	);

	private WwTags() {
	}

	public static boolean isBuiltinTag(String tagId) {
		return tagId != null && tagId.startsWith(PREFIX_BUILTIN);
	}

	public static boolean matches(Waypoint waypoint, String tagId) {
		if (waypoint == null || tagId == null || tagId.isBlank()) {
			return false;
		}
		if (!isBuiltinTag(tagId)) {
			return waypoint.hasCustomTagId(tagId);
		}
		return matchesBuiltin(waypoint, tagId);
	}

	private static boolean matchesBuiltin(Waypoint waypoint, String tagId) {
		if (tagId.equals(BUILTIN_CLUMPS)) {
			return waypoint.getType() == Waypoint.Type.CLUMP;
		}
		if (tagId.equals(BUILTIN_NORMAL_WAYPOINTS)) {
			return waypoint.getType() == Waypoint.Type.NORMAL;
		}
		if (tagId.equals(BUILTIN_LABEL_ONLY)) {
			return waypoint.getDisplayMode() == Waypoint.DisplayMode.LABEL_ONLY;
		}
		if (tagId.equals(BUILTIN_BLOCK_ONLY)) {
			return waypoint.getDisplayMode() == Waypoint.DisplayMode.BLOCK_ONLY;
		}
		if (tagId.equals(BUILTIN_HIDDEN)) {
			return waypoint.getDisplayMode() == Waypoint.DisplayMode.HIDDEN;
		}
		if (tagId.equals(BUILTIN_DEATH_WAYPOINTS)) {
			return waypoint.isDeathWaypoint();
		}
		if (tagId.equals(BUILTIN_HOPLITE_SUPPLY_DROP)) {
			return waypoint.isAutoSupplyDrop();
		}
		if (tagId.equals(BUILTIN_HOPLITE_AUTO_PICK)) {
			return wWaypointsClient.isAutoPickWaypoint(waypoint);
		}
		return false;
	}

	public static List<String> allTagIds(WwConfig cfg) {
		List<String> out = new ArrayList<>(BUILTIN_TAG_IDS);
		if (cfg != null && cfg.customTags != null) {
			for (WwConfig.CustomTag t : cfg.customTags) {
				if (t == null || t.id == null || t.id.isBlank()) continue;
				out.add(t.id);
			}
		}
		return out;
	}

	public static String displayName(WwConfig cfg, String tagId) {
		if (tagId == null || tagId.isBlank()) {
			return "";
		}
		if (tagId.equals(BUILTIN_CLUMPS)) return "clumps";
		if (tagId.equals(BUILTIN_NORMAL_WAYPOINTS)) return "normal waypoints";
		if (tagId.equals(BUILTIN_LABEL_ONLY)) return "label only";
		if (tagId.equals(BUILTIN_BLOCK_ONLY)) return "block only";
		if (tagId.equals(BUILTIN_HIDDEN)) return "hidden";
		if (tagId.equals(BUILTIN_DEATH_WAYPOINTS)) return "death waypoints";
		if (tagId.equals(BUILTIN_HOPLITE_AUTO_PICK)) return "hoplite auto pick";
		if (tagId.equals(BUILTIN_HOPLITE_SUPPLY_DROP)) return "hoplite supply drop";
		if (!isBuiltinTag(tagId)) {
			String name = WwTagRegistry.nameForId(cfg, tagId);
			return (name == null || name.isBlank()) ? "(missing tag)" : name;
		}
		return tagId;
	}
}

