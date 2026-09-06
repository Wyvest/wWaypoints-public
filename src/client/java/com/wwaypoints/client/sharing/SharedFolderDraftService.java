package com.wwaypoints.client.sharing;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointColors;

/** Owns the persisted visual marker for shared folders before their first invitation or after a mode change. */
public final class SharedFolderDraftService {
	public static final String ICON_ID = "wwaypoints:shared_folder_draft";

	private SharedFolderDraftService() {
	}

	public static boolean canCreate(SharingAuthService.Snapshot account) {
		return account != null
			&& account.status() == SharingAuthService.Status.SIGNED_IN
			&& account.patreonConnected();
	}

	/** Aqua base used by the existing blue shared-folder gradient. */
	public static int defaultColor() {
		return WaypointColors.presetRgb(true, 6);
	}

	public static void mark(Waypoint folder) {
		if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
			folder.setIconId(ICON_ID);
		}
	}

	public static boolean isDraft(Waypoint waypoint) {
		return waypoint != null
			&& waypoint.getType() == Waypoint.Type.FOLDER
			&& ICON_ID.equals(waypoint.getIconId());
	}
}
