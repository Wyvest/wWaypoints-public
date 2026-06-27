package com.wwaypoints.client;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WaypointMenuContextStore {
	private static final Map<String, Set<String>> FOLDED_GROUP_IDS_BY_CONTEXT = new HashMap<>();
	private static final Map<String, Set<String>> FOLDED_FOLDER_IDS_BY_CONTEXT = new HashMap<>();
	private static final Map<String, WaypointMenuNavigation.State> WAYPOINT_MENU_NAV_BY_CONTEXT = new HashMap<>();

	private WaypointMenuContextStore() {
	}

	public static Set<String> foldedGroupIds(String key) {
		return FOLDED_GROUP_IDS_BY_CONTEXT.getOrDefault(key, Collections.emptySet());
	}

	public static Set<String> foldedFolderIds(String key) {
		return FOLDED_FOLDER_IDS_BY_CONTEXT.getOrDefault(key, Collections.emptySet());
	}

	public static WaypointMenuNavigation.State menuNavigation(String key) {
		return WAYPOINT_MENU_NAV_BY_CONTEXT.computeIfAbsent(key, ignored -> new WaypointMenuNavigation.State());
	}

	public static WaypointMenuNavigation.State peekMenuNavigation(String key) {
		return WAYPOINT_MENU_NAV_BY_CONTEXT.get(key);
	}

	public static void setMenuNavigation(String key, List<WaypointMenuNavigation.Entry> stack) {
		menuNavigation(key).setStack(stack);
	}

	public static boolean allowsWaypoint(String key, WaypointManager manager, String waypointId) {
		if (waypointId == null) {
			return false;
		}
		WaypointMenuNavigation.State state = peekMenuNavigation(key);
		if (state == null || state.stack().isEmpty()) {
			return true;
		}
		return state.allowsWaypoint(manager, waypointId);
	}

	public static void sanitizeMenuNavigation(String key, WaypointManager manager) {
		WaypointMenuNavigation.State state = peekMenuNavigation(key);
		if (state == null) {
			return;
		}
		boolean changed = state.sanitize(manager);
		// Keep an empty State object in the map; screens may hold and mutate that reference.
		if (changed) {
			WAYPOINT_MENU_NAV_BY_CONTEXT.put(key, state);
		}
	}

	public static void setFoldedGroupIds(String key, Set<String> foldedIds) {
		if (foldedIds == null || foldedIds.isEmpty()) {
			FOLDED_GROUP_IDS_BY_CONTEXT.remove(key);
			return;
		}
		FOLDED_GROUP_IDS_BY_CONTEXT.put(key, new HashSet<>(foldedIds));
	}

	public static void setFoldedFolderIds(String key, Set<String> foldedIds) {
		if (foldedIds == null || foldedIds.isEmpty()) {
			FOLDED_FOLDER_IDS_BY_CONTEXT.remove(key);
			return;
		}
		FOLDED_FOLDER_IDS_BY_CONTEXT.put(key, new HashSet<>(foldedIds));
	}

	public static void applyLoadedState(String key, WaypointStorage.LoadResult loaded) {
		Set<String> groups = loaded != null && loaded.foldedGroupIds() != null ? new HashSet<>(loaded.foldedGroupIds()) : Collections.emptySet();
		Set<String> folders = loaded != null && loaded.foldedFolderIds() != null ? new HashSet<>(loaded.foldedFolderIds()) : Collections.emptySet();
		List<WaypointMenuNavigation.Entry> navStack = loaded != null && loaded.waypointMenuNavStack() != null ? new java.util.ArrayList<>(loaded.waypointMenuNavStack()) : Collections.emptyList();

		setFoldedGroupIds(key, groups);
		setFoldedFolderIds(key, folders);

		WaypointMenuNavigation.State nav = new WaypointMenuNavigation.State();
		nav.setStack(navStack);
		WAYPOINT_MENU_NAV_BY_CONTEXT.put(key, nav);
	}

	public static void clearAll() {
		FOLDED_GROUP_IDS_BY_CONTEXT.clear();
		FOLDED_FOLDER_IDS_BY_CONTEXT.clear();
		WAYPOINT_MENU_NAV_BY_CONTEXT.clear();
	}
}
