package com.wwaypoints.client.sharing;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;

import java.util.UUID;

/** An independent local copy survives an ambiguous disband response or a world switch. */
final class SharedFolderModeRecovery {
	private SharedFolderModeRecovery() { }

	static Waypoint copy(WaypointManager manager, Waypoint folder) {
		Waypoint recovery = WaypointSharingCodec.importOneTime(manager,
			WaypointSharingCodec.snapshotFolder(manager, folder.getId()), "mode-recovery-" + UUID.randomUUID());
		if (recovery != null) {
			recovery.setName(folder.getName() + " (recovery)");
			recovery.setLocked(false);
			SharedFolderDraftService.mark(recovery);
		}
		return recovery;
	}
}
