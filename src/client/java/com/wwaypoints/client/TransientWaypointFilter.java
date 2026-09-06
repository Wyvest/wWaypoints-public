package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds a persistence view that omits ephemeral Party Folder data. */
public final class TransientWaypointFilter {
	private TransientWaypointFilter() {
	}

	public static Snapshot filter(
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumps,
		Map<String, GroupData> groups,
		Map<String, FolderData> folders,
		Set<String> transientIds
	) {
		Set<String> excluded = transientIds != null ? transientIds : Set.of();
		if (excluded.isEmpty()) {
			return new Snapshot(waypoints, clumps, groups, folders);
		}
		List<Waypoint> persistentWaypoints = new ArrayList<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint != null && !excluded.contains(waypoint.getId())) persistentWaypoints.add(waypoint);
		}
		Map<String, ClumpData> persistentClumps = new HashMap<>();
		for (Map.Entry<String, ClumpData> entry : clumps.entrySet()) {
			if (!excluded.contains(entry.getKey())) persistentClumps.put(entry.getKey(), entry.getValue());
		}
		Map<String, GroupData> persistentGroups = new HashMap<>();
		for (Map.Entry<String, GroupData> entry : groups.entrySet()) {
			if (excluded.contains(entry.getKey())) continue;
			GroupData copy = new GroupData(entry.getKey());
			for (String memberId : entry.getValue().getMemberIds()) {
				if (!excluded.contains(memberId)) copy.addMember(memberId);
			}
			persistentGroups.put(entry.getKey(), copy);
		}
		Map<String, FolderData> persistentFolders = new HashMap<>();
		for (Map.Entry<String, FolderData> entry : folders.entrySet()) {
			if (excluded.contains(entry.getKey())) continue;
			FolderData copy = new FolderData(entry.getKey());
			for (String memberId : entry.getValue().getMemberIds()) {
				if (!excluded.contains(memberId)) copy.addMember(memberId);
			}
			persistentFolders.put(entry.getKey(), copy);
		}
		return new Snapshot(persistentWaypoints, persistentClumps, persistentGroups, persistentFolders);
	}

	public record Snapshot(
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumps,
		Map<String, GroupData> groups,
		Map<String, FolderData> folders
	) {
	}
}
