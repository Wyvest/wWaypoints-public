package com.wwaypoints.client;

/** Resolves effective visibility and locking through group/folder ancestry. */
final class WaypointContainerVisibility {
	private final WaypointManager manager;

	WaypointContainerVisibility(WaypointManager manager) {
		this.manager = manager;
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
		for (String folderId : manager.getFolderPathForWaypoint(waypoint.getId())) {
			if (hiddenOutsideScope(manager.getById(folderId), navigation, WaypointMenuNavigation.ScopeType.FOLDER, folderId)) return true;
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
		java.util.List<String> path = manager.getFolderPathForWaypoint(waypoint.getId());
		for (int i = path.size() - 1; i >= 0; i--) {
			Waypoint folder = manager.getById(path.get(i));
			if (folder != null && folder.isLocked()) return folder;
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
		for (WaypointMenuNavigation.Entry entry : navigation.stack()) {
			if (entry != null && entry.type() == type && id.equals(entry.id())) {
				return true;
			}
		}
		return false;
	}
}
