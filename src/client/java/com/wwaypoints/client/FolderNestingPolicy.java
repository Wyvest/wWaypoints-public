package com.wwaypoints.client;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import com.wwaypoints.client.sharing.WaypointSharingService;

/** Keeps special folder roots out of ordinary folder hierarchies. */
final class FolderNestingPolicy {
	private FolderNestingPolicy() {
	}

	static boolean canNest(WaypointManager manager, Waypoint parent, Waypoint child) {
		if (manager == null || parent == null || child == null || child.getType() != Waypoint.Type.FOLDER) return false;
		if (isSystemFolder(parent) || topLevelOnly(manager, child)) return false;
		return manager.canNestFolder(parent.getId(), child.getId());
	}

	static boolean isSystemFolder(Waypoint folder) {
		return WaypointsClient.isSystemDeathsFolder(folder) || WaypointsClient.isSystemHopliteFolder(folder);
	}

	private static boolean topLevelOnly(WaypointManager manager, Waypoint folder) {
		if (isSystemFolder(folder) || SharedFolderDraftService.isDraft(folder)) return true;
		// Managed-folder state belongs to the live client manager; isolated managers are used by codecs and tests.
		if (manager != WaypointsClient.waypointManager) return false;
		String id = folder.getId();
		if (id != null && id.equals(PartySyncService.get().snapshot().localFolderId())) return true;
		return WaypointSharingService.get().isSharedFolderRoot(id);
	}
}
