package com.wwaypoints.client;

import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class WaypointMenuContextService {
	private WaypointMenuContextService() {
	}

	public static String contextKey(String worldId, String dimensionId, Function<String, String> canonicalizeDimensionId) {
		String wid = (worldId == null || worldId.isBlank()) ? "unknown" : worldId;
		String dim = (dimensionId == null || dimensionId.isBlank()) ? "minecraft:overworld" : canonicalizeDimensionId.apply(dimensionId);
		return wid + "|" + dim;
	}

	public static Set<String> foldedGroupIds(String contextKey) {
		return WaypointMenuContextStore.foldedGroupIds(contextKey);
	}

	public static Set<String> foldedFolderIds(String contextKey) {
		return WaypointMenuContextStore.foldedFolderIds(contextKey);
	}

	public static WaypointMenuNavigation.State navigation(String contextKey) {
		return WaypointMenuContextStore.menuNavigation(contextKey);
	}

	public static WaypointMenuNavigation.State peekNavigation(String contextKey) {
		return WaypointMenuContextStore.peekMenuNavigation(contextKey);
	}

	public static boolean itemFocusActive(String contextKey) {
		return navigation(contextKey).activeType() == WaypointMenuNavigation.ScopeType.ITEM;
	}

	public static void setNavigation(String contextKey, List<WaypointMenuNavigation.Entry> stack) {
		WaypointMenuContextStore.setMenuNavigation(contextKey, stack);
	}

	public static boolean allowsWaypoint(String contextKey, WaypointManager manager, String waypointId) {
		return WaypointMenuContextStore.allowsWaypoint(contextKey, manager, waypointId);
	}

	public static void sanitizeNavigation(String contextKey, WaypointManager manager) {
		WaypointMenuContextStore.sanitizeMenuNavigation(contextKey, manager);
	}

	public static void setFoldedGroupIds(String contextKey, Set<String> foldedIds) {
		WaypointMenuContextStore.setFoldedGroupIds(contextKey, foldedIds);
	}

	public static void setFoldedFolderIds(String contextKey, Set<String> foldedIds) {
		WaypointMenuContextStore.setFoldedFolderIds(contextKey, foldedIds);
	}

	public static void applyFoldedState(String contextKey, WaypointStorage.LoadResult loaded) {
		WaypointMenuContextStore.applyLoadedState(contextKey, loaded);
	}

	public static void clearAll() {
		WaypointMenuContextStore.clearAll();
	}
}
