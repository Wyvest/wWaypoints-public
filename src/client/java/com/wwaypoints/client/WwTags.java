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
	public static final String BUILTIN_HOPLITE = PREFIX_BUILTIN + "hoplite";

	public static final List<String> BUILTIN_TAG_IDS = List.of(
		BUILTIN_NORMAL_WAYPOINTS,
		BUILTIN_CLUMPS,
		BUILTIN_LABEL_ONLY,
		BUILTIN_BLOCK_ONLY,
		BUILTIN_HIDDEN,
		BUILTIN_DEATH_WAYPOINTS,
		BUILTIN_HOPLITE
	);

	/** Built-in tags that are auto-derived and not user-toggleable. */
	public static final List<String> AUTO_BUILTIN_TAG_IDS = List.of(
		BUILTIN_NORMAL_WAYPOINTS,
		BUILTIN_CLUMPS,
		BUILTIN_LABEL_ONLY,
		BUILTIN_BLOCK_ONLY,
		BUILTIN_DEATH_WAYPOINTS,
		BUILTIN_HOPLITE
	);

	private WwTags() {
	}

	public static boolean isFeatureTagEnabled(WwConfig cfg, String tagId) {
		if (tagId == null) {
			return false;
		}
		// Default to enabled for null config (early init / safety).
		if (tagId.equals(BUILTIN_DEATH_WAYPOINTS)) {
			return cfg == null || cfg.deathWaypoints;
		}
		if (tagId.equals(BUILTIN_HOPLITE)) {
			return cfg == null || cfg.hopliteEnabled;
		}
		return true;
	}

	public static boolean isBuiltinTag(String tagId) {
		return tagId != null && tagId.startsWith(PREFIX_BUILTIN);
	}

	public static boolean matches(Waypoint waypoint, String tagId) {
		if (waypoint == null || tagId == null || tagId.isBlank()) {
			return false;
		}
		// Hidden is a real stored tag (user-toggleable), not an auto-derived style.
		if (tagId.equals(BUILTIN_HIDDEN)) {
			if (waypoint.hasCustomTagId(BUILTIN_HIDDEN) || waypoint.getDisplayMode() == Waypoint.DisplayMode.HIDDEN) {
				return true;
			}
			try {
				WaypointManager wm = wWaypointsClient.waypointManager;
				if (wm == null) {
					return false;
				}
				String groupId = wm.getGroupIdForWaypoint(waypoint.getId());
				if (groupId == null) {
					return false;
				}
				Waypoint group = wm.getById(groupId);
				return group != null && (group.hasCustomTagId(BUILTIN_HIDDEN) || group.getDisplayMode() == Waypoint.DisplayMode.HIDDEN);
			} catch (Throwable ignored) {
				return false;
			}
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
		if (tagId.equals(BUILTIN_DEATH_WAYPOINTS)) {
			if (!isFeatureTagEnabled(wWaypointsClient.getConfig(), tagId)) {
				return false;
			}
			return waypoint.isDeathWaypoint();
		}
		if (tagId.equals(BUILTIN_HOPLITE)) {
			if (!isFeatureTagEnabled(wWaypointsClient.getConfig(), tagId)) {
				return false;
			}
			return waypoint.isAutoSupplyDrop() || wWaypointsClient.isAutoPickWaypoint(waypoint);
		}
		return false;
	}

	public static List<String> autoTagsForWaypoint(Waypoint waypoint) {
		if (waypoint == null) {
			return List.of();
		}
		List<String> out = new ArrayList<>();
		WwConfig cfg = wWaypointsClient.getConfig();
		for (String id : AUTO_BUILTIN_TAG_IDS) {
			if (!isFeatureTagEnabled(cfg, id)) {
				continue;
			}
			if (matchesBuiltin(waypoint, id)) {
				out.add(id);
			}
		}
		return out;
	}

	/**
	 * Tag ids shown in the Waypoints menu tag filter list (excluding the special "All" value).
	 */
	public static List<String> tagFilterIdsForWaypointMenu(WwConfig cfg) {
		List<String> out = new ArrayList<>();
		if (cfg == null || cfg.showBuiltinTagSingle) out.add(BUILTIN_NORMAL_WAYPOINTS);
		if (cfg == null || cfg.showBuiltinTagClumps) out.add(BUILTIN_CLUMPS);
		if (cfg == null || cfg.showBuiltinTagLabelOnly) out.add(BUILTIN_LABEL_ONLY);
		if (cfg == null || cfg.showBuiltinTagBlockOnly) out.add(BUILTIN_BLOCK_ONLY);

		if (isFeatureTagEnabled(cfg, BUILTIN_DEATH_WAYPOINTS)) {
			out.add(BUILTIN_DEATH_WAYPOINTS);
		}
		if (isFeatureTagEnabled(cfg, BUILTIN_HOPLITE)) {
			out.add(BUILTIN_HOPLITE);
		}

		// Hidden is always available as a filter option (but not user-managed like normal tags).
		out.add(BUILTIN_HIDDEN);

		if (cfg != null && cfg.customTags != null) {
			for (WwConfig.CustomTag t : cfg.customTags) {
				if (t == null || t.id == null || t.id.isBlank()) continue;
				if (!t.enabled) continue;
				out.add(t.id);
			}
		}
		return out;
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
		if (tagId.equals(BUILTIN_CLUMPS)) return "Clumps";
		if (tagId.equals(BUILTIN_NORMAL_WAYPOINTS)) return "Single";
		if (tagId.equals(BUILTIN_LABEL_ONLY)) return "Label Only";
		if (tagId.equals(BUILTIN_BLOCK_ONLY)) return "Block Only";
		if (tagId.equals(BUILTIN_HIDDEN)) return "Hidden";
		if (tagId.equals(BUILTIN_DEATH_WAYPOINTS)) return "Deaths";
		if (tagId.equals(BUILTIN_HOPLITE)) return "Hoplite";
		if (!isBuiltinTag(tagId)) {
			String name = WwTagRegistry.nameForId(cfg, tagId);
			return (name == null || name.isBlank()) ? "(missing tag)" : name;
		}
		return tagId;
	}
}
