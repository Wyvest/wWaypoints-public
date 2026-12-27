package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Resolves and validates the single-parent folder tree. */
final class WaypointFolderHierarchy {
	static final int MAX_DEPTH = 2;

	private final WaypointManager manager;
	private final Map<String, String> parentByItemId;
	private final Map<String, FolderData> foldersById;

	WaypointFolderHierarchy(
		WaypointManager manager,
		Map<String, String> parentByItemId,
		Map<String, FolderData> foldersById
	) {
		this.manager = manager;
		this.parentByItemId = parentByItemId;
		this.foldersById = foldersById;
	}

	List<String> pathForWaypoint(String waypointId) {
		return pathFromParent(parentByItemId.get(groupOrSelf(waypointId)));
	}

	private String groupOrSelf(String waypointId) {
		String groupId = manager.getGroupIdForWaypoint(waypointId);
		return groupId != null ? groupId : waypointId;
	}

	// Visibility, locking and scope checks follow the validated single-parent index without building lists.
	Waypoint parentOf(String itemId) {
		String parentId = parentByItemId.get(itemId);
		if (parentId == null || parentId.equals(itemId)) return null;
		Waypoint parent = manager.getById(parentId);
		return parent != null && parent.getType() == Waypoint.Type.FOLDER ? parent : null;
	}

	boolean containsWaypoint(String folderId, String waypointId) {
		String itemId = groupOrSelf(waypointId);
		for (int depth = 0; depth < MAX_DEPTH; ++depth) {
			Waypoint folder = parentOf(itemId);
			if (folder == null) return false;
			itemId = folder.getId();
			if (itemId.equals(folderId)) return true;
		}
		return false;
	}

	List<String> pathToFolder(String folderId) {
		if (!isFolder(folderId)) return List.of();
		List<String> path = pathFromParent(parentByItemId.get(folderId));
		if (path.size() >= MAX_DEPTH) return path;
		List<String> result = new ArrayList<>(path.size() + 1);
		result.addAll(path);
		result.add(folderId);
		return List.copyOf(result);
	}

	boolean canNest(String parentFolderId, String childFolderId) {
		if (!isFolder(parentFolderId) || !isFolder(childFolderId) || parentFolderId.equals(childFolderId)) {
			return false;
		}
		if (pathToFolder(parentFolderId).contains(childFolderId)) {
			return false;
		}
		int parentDepth = pathToFolder(parentFolderId).size();
		return parentDepth > 0 && parentDepth + subtreeDepth(childFolderId, new HashSet<>()) <= MAX_DEPTH;
	}

	boolean canHoldNewFolder(String parentFolderId) {
		int parentDepth = pathToFolder(parentFolderId).size();
		return parentDepth > 0 && parentDepth < MAX_DEPTH;
	}

	boolean wouldCreateCycle(String parentFolderId, String childFolderId) {
		if (parentFolderId == null || childFolderId == null || parentFolderId.equals(childFolderId)) return true;
		Set<String> visited = new HashSet<>();
		String current = parentFolderId;
		while (current != null && visited.add(current)) {
			if (childFolderId.equals(current)) return true;
			current = parentByItemId.get(current);
		}
		return current != null;
	}

	void pruneAndReindex(List<Waypoint> waypoints) {
		parentByItemId.clear();
		for (String folderId : new ArrayList<>(foldersById.keySet())) {
			Waypoint folder = manager.getById(folderId);
			if (folder == null || folder.getType() != Waypoint.Type.FOLDER) foldersById.remove(folderId);
		}
		for (Waypoint folder : waypoints) {
			if (folder == null || folder.getType() != Waypoint.Type.FOLDER) continue;
			FolderData data = foldersById.get(folder.getId());
			if (data == null) continue;
			for (String memberId : new ArrayList<>(data.getMemberIds())) {
				Waypoint member = manager.getById(memberId);
				if (member == null || parentByItemId.containsKey(memberId)
					|| member.getType() == Waypoint.Type.FOLDER && wouldCreateCycle(folder.getId(), memberId)) {
					data.removeMember(memberId);
				} else parentByItemId.put(memberId, folder.getId());
			}
		}
		for (Waypoint folder : waypoints) {
			if (folder == null || folder.getType() != Waypoint.Type.FOLDER || !exceedsMaxDepth(folder.getId())) continue;
			String parentId = parentByItemId.remove(folder.getId());
			FolderData parent = foldersById.get(parentId);
			if (parent != null) parent.removeMember(folder.getId());
		}
	}

	private boolean exceedsMaxDepth(String folderId) {
		Set<String> visited = new HashSet<>();
		String current = folderId;
		for (int depth = 1; current != null && visited.add(current); depth++) {
			if (depth > MAX_DEPTH) return true;
			current = parentByItemId.get(current);
		}
		return current != null;
	}

	private List<String> pathFromParent(String directParentId) {
		if (directParentId == null) return List.of();
		List<String> reversed = new ArrayList<>();
		Set<String> visited = new HashSet<>();
		String current = directParentId;
		while (current != null && reversed.size() < MAX_DEPTH && visited.add(current) && isFolder(current)) {
			reversed.add(current);
			current = parentByItemId.get(current);
		}
		Collections.reverse(reversed);
		return List.copyOf(reversed);
	}

	private int subtreeDepth(String folderId, Set<String> visiting) {
		if (!visiting.add(folderId)) return MAX_DEPTH + 1;
		int depth = 1;
		FolderData data = foldersById.get(folderId);
		if (data != null) {
			for (String memberId : data.getMemberIds()) {
				if (isFolder(memberId)) depth = Math.max(depth, 1 + subtreeDepth(memberId, visiting));
			}
		}
		visiting.remove(folderId);
		return depth;
	}

	private boolean isFolder(String id) {
		Waypoint waypoint = manager.getById(id);
		return waypoint != null && waypoint.getType() == Waypoint.Type.FOLDER;
	}
}
