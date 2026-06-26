package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import java.util.HashSet;
import java.util.Set;

final class WaypointListFoldStateStore {
	private WaypointListFoldStateStore() {
	}

	static void loadGroups(Set<String> foldedGroupIds) {
		foldedGroupIds.clear();
		Set<String> saved = WaypointsClient.getFoldedGroupIdsForCurrentContext();
		if (saved != null) {
			foldedGroupIds.addAll(saved);
		}
	}

	static void persistGroups(Set<String> foldedGroupIds) {
		WaypointsClient.setFoldedGroupIdsForCurrentContext(new HashSet<>(foldedGroupIds));
	}

	static void loadFolders(Set<String> foldedFolderIds) {
		foldedFolderIds.clear();
		Set<String> saved = WaypointsClient.getFoldedFolderIdsForCurrentContext();
		if (saved != null) {
			foldedFolderIds.addAll(saved);
		}
	}

	static void persistFolders(Set<String> foldedFolderIds) {
		WaypointsClient.setFoldedFolderIdsForCurrentContext(new HashSet<>(foldedFolderIds));
	}
}







