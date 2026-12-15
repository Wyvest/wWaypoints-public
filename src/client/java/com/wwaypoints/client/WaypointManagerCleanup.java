package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Owns destructive manager mutations and locked-container preservation rules. */
final class WaypointManagerCleanup {
	private final WaypointManager manager;
	private final List<Waypoint> waypoints;
	private final Map<String, Waypoint> waypointsById;
	private final Map<String, ClumpData> clumpsById;
	private final Map<String, GroupData> groupsById;
	private final Map<String, String> groupIdByWaypointId;
	private final Map<String, FolderData> foldersById;
	private final Map<String, String> folderIdByWaypointId;

	WaypointManagerCleanup(
		WaypointManager manager,
		List<Waypoint> waypoints,
		Map<String, Waypoint> waypointsById,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, String> groupIdByWaypointId,
		Map<String, FolderData> foldersById,
		Map<String, String> folderIdByWaypointId
	) {
		this.manager = manager;
		this.waypoints = waypoints;
		this.waypointsById = waypointsById;
		this.clumpsById = clumpsById;
		this.groupsById = groupsById;
		this.groupIdByWaypointId = groupIdByWaypointId;
		this.foldersById = foldersById;
		this.folderIdByWaypointId = folderIdByWaypointId;
	}

	void remove(Waypoint waypoint) {
		// A delayed action may still hold the object from before an import, undo or dimension change.
		if (waypoint == null || waypointsById.get(waypoint.getId()) != waypoint) {
			return;
		}
		// Remove it from the live index first. Ungrouping otherwise returns a live member to its parent folder.
		waypoints.remove(waypoint);
		waypointsById.remove(waypoint.getId());
		manager.removeWaypointFromFolder(waypoint.getId());
		if (waypoint.getType() == Waypoint.Type.FOLDER) {
			FolderData folder = foldersById.remove(waypoint.getId());
			if (folder != null) {
				for (String memberId : folder.getMemberIds()) {
					folderIdByWaypointId.remove(memberId);
				}
			}
		}
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			GroupData group = groupsById.remove(waypoint.getId());
			if (group != null) {
				for (String memberId : group.getMemberIds()) {
					groupIdByWaypointId.remove(memberId);
				}
			}
		} else {
			manager.removeWaypointFromGroup(waypoint.getId());
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			clumpsById.remove(waypoint.getId());
			manager.markClumpDisplayNamesDirty();
		}
	}

	void clearAll() {
		waypoints.clear();
		waypointsById.clear();
		clumpsById.clear();
		groupsById.clear();
		groupIdByWaypointId.clear();
		foldersById.clear();
		folderIdByWaypointId.clear();
		manager.markClumpDisplayNamesDirty();
	}

	void clearUnlocked(String tagId) {
		Set<String> protectedIds = lockedIdsIncludingContainerContents();
		List<Waypoint> toRemove = new ArrayList<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			if (tagId != null && !tagId.isBlank() && waypoint.isLocked()) {
				continue;
			}
			if (!protectedIds.contains(waypoint.getId()) && matchesTagFilter(tagId)) {
				toRemove.add(waypoint);
			}
		}
		for (Waypoint waypoint : toRemove) {
			remove(waypoint);
		}
	}

	private Set<String> lockedIdsIncludingContainerContents() {
		Set<String> protectedIds = new HashSet<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint != null && waypoint.isLocked()) {
				protectedIds.add(waypoint.getId());
			}
		}
		boolean changed;
		do {
			changed = false;
			for (String id : new ArrayList<>(protectedIds)) {
				Waypoint waypoint = id != null ? manager.getById(id) : null;
				if (waypoint == null) {
					continue;
				}
				if (waypoint.getType() == Waypoint.Type.GROUP) {
					changed |= addMembers(groupsById.get(id), protectedIds);
				} else if (waypoint.getType() == Waypoint.Type.FOLDER) {
					changed |= addMembers(foldersById.get(id), protectedIds);
				}
			}
		} while (changed);
		return protectedIds;
	}

	private static boolean addMembers(GroupData group, Set<String> protectedIds) {
		return group != null && addMemberIds(group.getMemberIds(), protectedIds);
	}

	private static boolean addMembers(FolderData folder, Set<String> protectedIds) {
		return folder != null && addMemberIds(folder.getMemberIds(), protectedIds);
	}

	private static boolean addMemberIds(List<String> memberIds, Set<String> protectedIds) {
		boolean changed = false;
		for (String memberId : memberIds) {
			changed |= memberId != null && protectedIds.add(memberId);
		}
		return changed;
	}

	private static boolean matchesTagFilter(String tagId) {
		// Tags were removed; preserve the legacy no-filter behavior.
		return tagId == null || tagId.isBlank();
	}
}
