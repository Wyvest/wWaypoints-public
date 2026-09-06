package com.wwaypoints.client;

public final class QuickCreateNavigationService {
	private QuickCreateNavigationService() {
	}

	public record QuickCreateContainer(String folderId, String groupId) {
	}

	public static boolean resetIfDeathsFolderActive(WaypointMenuNavigation.State nav, WaypointManager manager) {
		if (nav == null || nav.activeType() != WaypointMenuNavigation.ScopeType.FOLDER) {
			return false;
		}
		String folderId = nav.activeId();
		if (folderId == null || folderId.isBlank()) {
			return false;
		}
		Waypoint folder = manager.getById(folderId);
		if (!SystemFolderService.isDeathsFolder(folder)) {
			return false;
		}
		nav.resetToRoot();
		return true;
	}

	public static boolean navigateToContainerAfterQuickCreate(WaypointMenuNavigation.State nav, QuickCreateContainer container, WaypointManager manager) {
		if (nav == null || nav.activeType() != WaypointMenuNavigation.ScopeType.ITEM || container == null) {
			return false;
		}
		java.util.List<WaypointMenuNavigation.Entry> before = new java.util.ArrayList<>(nav.stack());

		String groupId = container.groupId();
		if (groupId != null && !groupId.isBlank()) {
			nav.enterGroup(groupId, manager);
		} else {
			String folderId = container.folderId();
			if (folderId != null && !folderId.isBlank()) {
				nav.enterFolder(folderId, manager);
			} else if (nav.canGoBack()) {
				nav.goBack();
			} else {
				nav.resetToRoot();
			}
		}
		return !before.equals(nav.stack());
	}

	public static QuickCreateContainer resolveContainer(WaypointMenuNavigation.State nav, WaypointManager manager) {
		if (nav == null) {
			return new QuickCreateContainer(null, null);
		}
		java.util.List<WaypointMenuNavigation.Entry> stack = nav.stack();
		if (stack.isEmpty()) {
			return new QuickCreateContainer(null, null);
		}

		int start = stack.size() - 1;
		WaypointMenuNavigation.Entry last = stack.get(start);
		if (last != null && last.type() == WaypointMenuNavigation.ScopeType.ITEM) {
			start--;
		}

		String folderCandidate = null;
		for (int i = start; i >= 0; i--) {
			WaypointMenuNavigation.Entry entry = stack.get(i);
			if (entry == null || entry.id() == null || entry.id().isBlank() || entry.type() == null) {
				continue;
			}
			if (entry.type() == WaypointMenuNavigation.ScopeType.GROUP) {
				Waypoint waypoint = manager.getById(entry.id());
				if (waypoint != null && waypoint.getType() == Waypoint.Type.GROUP) {
					return new QuickCreateContainer(null, entry.id());
				}
			} else if (entry.type() == WaypointMenuNavigation.ScopeType.FOLDER) {
				Waypoint waypoint = manager.getById(entry.id());
				if (waypoint != null && waypoint.getType() == Waypoint.Type.FOLDER && !SystemFolderService.isDeathsFolder(waypoint)) {
					if (folderCandidate == null) folderCandidate = entry.id();
				}
			}
		}

		return new QuickCreateContainer(folderCandidate, null);
	}

	public static void applyContainerToWaypoint(Waypoint created, QuickCreateContainer container, WaypointManager manager) {
		if (created == null || container == null) {
			return;
		}
		String groupId = container.groupId();
		if (groupId != null && !groupId.isBlank()) {
			Waypoint group = manager.getById(groupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP) {
				manager.addMemberToGroup(group, created);
				return;
			}
		}
		String folderId = container.folderId();
		if (folderId != null && !folderId.isBlank()) {
			Waypoint folder = manager.getById(folderId);
			if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
				manager.addMemberToFolder(folder, created);
			}
		}
	}
}
