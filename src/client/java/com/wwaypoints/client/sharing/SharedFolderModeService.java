package com.wwaypoints.client.sharing;

import com.wwaypoints.client.Waypoint;

/** Distinguishes durable shared folders from Hoplite-managed Party Folders. */
public final class SharedFolderModeService {
	public enum Mode { NORMAL, PARTY }

	private SharedFolderModeService() { }

	public static Mode mode(Waypoint folder) {
		return folder != null && folder.getId().equals(PartySyncService.get().snapshot().localFolderId())
			? Mode.PARTY : Mode.NORMAL;
	}
}
