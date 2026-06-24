package com.wwaypoints.client;

import java.util.List;

public final class DeathWaypointService {
	public static final int COLOR = 0xC8C8C8;
	public static final String LATEST_NAME = "\u2620 Latest Death";
	public static final String OLD_NAME = "\u2620 Old Death";
	private static final String DEFAULT_NAME_TEMPLATE = "\u2620 <status> Death";

	private DeathWaypointService() {
	}

	public static boolean isDeathWaypointLike(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return false;
		}
		if (waypoint.isDeathWaypoint()) {
			return true;
		}
		String name = waypoint.getName();
		return LATEST_NAME.equals(name) || OLD_NAME.equals(name);
	}

	public static int limit(ModConfig config) {
		int value = config != null ? config.deathWaypointLimit : 8;
		if (value <= 0) {
			return 8;
		}
		return Math.max(1, Math.min(32, value));
	}

	public static boolean trimToLimit(WaypointManager manager, int limit) {
		if (manager == null) {
			return false;
		}
		List<Waypoint> internal = manager.getInternal();
		if (internal == null || internal.isEmpty()) {
			return false;
		}
		int capped = Math.max(1, Math.min(32, limit));

		java.util.ArrayList<Waypoint> deaths = new java.util.ArrayList<>();
		for (Waypoint waypoint : internal) {
			if (isDeathWaypointLike(waypoint)) {
				deaths.add(waypoint);
			}
		}
		if (deaths.size() <= capped) {
			return false;
		}

		Waypoint latest = null;
		for (int i = deaths.size() - 1; i >= 0; i--) {
			Waypoint waypoint = deaths.get(i);
			if (waypoint != null && isLatestName(waypoint.getName(), null)) {
				latest = waypoint;
				break;
			}
		}
		if (latest == null) {
			latest = deaths.get(deaths.size() - 1);
		}

		java.util.LinkedHashSet<String> keepIds = new java.util.LinkedHashSet<>();
		if (latest != null) {
			keepIds.add(latest.getId());
		}
		for (int i = deaths.size() - 1; i >= 0 && keepIds.size() < capped; i--) {
			Waypoint waypoint = deaths.get(i);
			if (waypoint == null) continue;
			keepIds.add(waypoint.getId());
		}

		boolean changed = false;
		for (Waypoint waypoint : deaths) {
			if (waypoint == null) continue;
			if (keepIds.contains(waypoint.getId())) continue;
			manager.removeWaypoint(waypoint);
			changed = true;
		}
		return changed;
	}

	public static boolean updateVisibility(WaypointManager manager, boolean enabled, java.util.LinkedHashSet<String> autoHiddenIds) {
		if (manager == null) {
			return false;
		}
		List<Waypoint> internal = manager.getInternal();
		if (internal == null || internal.isEmpty()) {
			return false;
		}
		boolean changed = false;
		for (Waypoint waypoint : internal) {
			if (!isDeathWaypointLike(waypoint)) {
				continue;
			}

			String id = waypoint.getId();
			if (!enabled) {
				if (waypoint.getDisplayMode() == Waypoint.DisplayMode.HIDDEN) {
					waypoint.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
					changed = true;
				}
				if (!waypoint.isHidden()) {
					waypoint.setHidden(true);
					changed = true;
					if (id != null && !id.isBlank()) {
						autoHiddenIds.add(id);
					}
				}
				continue;
			}

			if (id == null || id.isBlank()) {
				continue;
			}
			if (!autoHiddenIds.contains(id)) {
				continue;
			}
			if (waypoint.isHidden()) {
				waypoint.setHidden(false);
				changed = true;
			}
			if (waypoint.getDisplayMode() == Waypoint.DisplayMode.HIDDEN) {
				waypoint.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
				changed = true;
			}
			autoHiddenIds.remove(id);
		}
		return changed;
	}

	public static boolean renameExistingToOld(WaypointManager manager, ModConfig config) {
		if (manager == null) {
			return false;
		}
		List<Waypoint> internal = manager.getInternal();
		if (internal == null || internal.isEmpty()) {
			return false;
		}
		boolean changed = false;
		int deathNumber = 2;
		for (Waypoint waypoint : internal) {
			if (!isDeathWaypointLike(waypoint)) {
				continue;
			}
			if (!waypoint.isDeathWaypoint()) {
				waypoint.setDeathWaypoint(true);
				changed = true;
			}
			String oldName = displayName(config, "Old", deathNumber++);
			if (!oldName.equals(waypoint.getName())) {
				waypoint.setName(oldName);
				changed = true;
			}
		}
		return changed;
	}

	public static boolean isLatestName(String name, ModConfig config) {
		return LATEST_NAME.equals(name) || displayName(config, "Latest", 1).equals(name);
	}

	public static String displayName(ModConfig config, String status, int number) {
		ModConfig.HopliteAppearance appearance = config != null ? config.deathWaypointAppearance : null;
		String template = appearance != null ? appearance.waypointName : null;
		if (template == null || template.isBlank()) {
			template = DEFAULT_NAME_TEMPLATE;
		}
		String resolvedStatus = status != null && !status.isBlank() ? status : "Death";
		int resolvedNumber = Math.max(1, number);
		return template
			.replace("<status>", resolvedStatus)
			.replace("<#>", Integer.toString(resolvedNumber));
	}

	public static boolean deleteOnArrivalDefault(ModConfig config) {
		return config == null || config.deathWaypointDeleteOnArrivalDefault == null || config.deathWaypointDeleteOnArrivalDefault;
	}

	public static void applyStyle(Waypoint waypoint, String name, ModConfig config) {
		if (waypoint == null) return;
		if (name != null) {
			waypoint.setName(name);
		}
		waypoint.setDeathWaypoint(true);
		waypoint.setDeleteOnArrivalOverride(deleteOnArrivalDefault(config));

		ModConfig.HopliteAppearance appearance = config != null ? config.deathWaypointAppearance : ModConfig.defaultDeathWaypointAppearance();
		HopliteWaypointStyle.apply(waypoint, appearance, true);

		waypoint.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
		waypoint.setRenderThroughWallsOverride(Boolean.FALSE);
		waypoint.setFillOpacityPercentOverride(0);
		waypoint.setOutlineOpacityPercentOverride(0);
	}
}
