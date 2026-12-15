package com.wwaypoints.client;

/** Resolves effective visibility and locking through group/folder ancestry. */
final class WaypointContainerVisibility {
	private final WaypointManager manager;
	private final WaypointFolderHierarchy folders;

	WaypointContainerVisibility(WaypointManager manager, WaypointFolderHierarchy folders) {
		this.manager = manager;
		this.folders = folders;
	}

	boolean isHidden(Waypoint waypoint, WaypointMenuNavigation.State navigation) {
		if (waypoint == null) {
			return false;
		}
		if (waypoint.isHidden()) {
			if (waypoint.getType() == Waypoint.Type.GROUP
				&& isContainerInScope(navigation, WaypointMenuNavigation.ScopeType.GROUP, waypoint.getId())) {
				return false;
			}
			return true;
		}
		String groupId = manager.getGroupIdForWaypoint(waypoint.getId());
		if (groupId != null) {
			Waypoint group = manager.getById(groupId);
			if (hiddenOutsideScope(group, navigation, WaypointMenuNavigation.ScopeType.GROUP, groupId)) {
				return true;
			}
		}
		String itemId = groupId != null ? groupId : waypoint.getId();
		for (int depth = 0; depth < WaypointFolderHierarchy.MAX_DEPTH; ++depth) {
			Waypoint folder = folders.parentOf(itemId);
			if (folder == null) return false;
			itemId = folder.getId();
			if (hiddenOutsideScope(folder, navigation, WaypointMenuNavigation.ScopeType.FOLDER, itemId)) return true;
		}
		return false;
	}

	boolean isLocked(Waypoint waypoint) {
		return lockedContainer(waypoint) != null;
	}

	Waypoint lockedContainer(Waypoint waypoint) {
		if (waypoint == null) {
			return null;
		}
		if (waypoint.isLocked()) {
			return waypoint;
		}
		String groupId = manager.getGroupIdForWaypoint(waypoint.getId());
		if (groupId != null) {
			Waypoint group = manager.getById(groupId);
			if (group != null && group.isLocked()) {
				return group;
			}
		}
		String itemId = groupId != null ? groupId : waypoint.getId();
		for (int depth = 0; depth < WaypointFolderHierarchy.MAX_DEPTH; ++depth) {
			Waypoint folder = folders.parentOf(itemId);
			if (folder == null || folder.isLocked()) return folder;
			itemId = folder.getId();
		}
		return null;
	}

	private static boolean hiddenOutsideScope(
		Waypoint container,
		WaypointMenuNavigation.State navigation,
		WaypointMenuNavigation.ScopeType type,
		String id
	) {
		return container != null && container.isHidden() && !isContainerInScope(navigation, type, id);
	}

	private static boolean isContainerInScope(WaypointMenuNavigation.State navigation, WaypointMenuNavigation.ScopeType type, String id) {
		if (navigation == null || id == null) {
			return false;
		}
		var stack = navigation.stack();
		for (int i = 0; i < stack.size(); i++) {
			WaypointMenuNavigation.Entry entry = stack.get(i);
			if (entry != null && entry.type() == type && id.equals(entry.id())) {
				return true;
			}
		}
		return false;
	}
}
