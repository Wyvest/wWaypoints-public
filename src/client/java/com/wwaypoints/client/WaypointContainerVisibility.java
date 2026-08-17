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
			String folderId = manager.getFolderIdForWaypoint(groupId);
			return hiddenOutsideScope(manager.getById(folderId), navigation, WaypointMenuNavigation.ScopeType.FOLDER, folderId);
		}
		String folderId = manager.getFolderIdForWaypoint(waypoint.getId());
		return hiddenOutsideScope(manager.getById(folderId), navigation, WaypointMenuNavigation.ScopeType.FOLDER, folderId);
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
			String folderId = manager.getFolderIdForWaypoint(groupId);
			Waypoint folder = folderId != null ? manager.getById(folderId) : null;
			return folder != null && folder.isLocked() ? folder : null;
		}
		String folderId = manager.getFolderIdForWaypoint(waypoint.getId());
		Waypoint folder = folderId != null ? manager.getById(folderId) : null;
		return folder != null && folder.isLocked() ? folder : null;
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
