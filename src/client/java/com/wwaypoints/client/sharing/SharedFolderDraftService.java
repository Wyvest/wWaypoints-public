package com.wwaypoints.client.sharing;

import com.wwaypoints.client.Waypoint;

/** Owns the local marker for shared-folder previews that are not connected to backend sharing yet. */
public final class SharedFolderDraftService {
	public static final String ICON_ID = "wwaypoints:shared_folder_draft";

	private SharedFolderDraftService() {
	}

	public static boolean canCreate(SharingAuthService.Snapshot account) {
		return account != null
			&& account.status() == SharingAuthService.Status.SIGNED_IN
			&& account.patreonConnected();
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
