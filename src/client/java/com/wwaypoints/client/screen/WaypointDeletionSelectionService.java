package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class WaypointDeletionSelectionService {
	private WaypointDeletionSelectionService() {
	}

	static List<Waypoint> expandSelectionForDeletion(List<Waypoint> selection, WaypointManager manager) {
		if (selection == null || selection.isEmpty() || manager == null) {
			return selection != null ? selection : List.of();
		}
		Set<String> ids = new HashSet<>();
		ArrayDeque<String> queue = new ArrayDeque<>();
		for (Waypoint wp : selection) {
			if (wp == null || wp.getId() == null) continue;
			if (ids.add(wp.getId()) && (wp.getType() == Waypoint.Type.GROUP || wp.getType() == Waypoint.Type.FOLDER)) {
				queue.add(wp.getId());
			}
		}

		while (!queue.isEmpty()) {
			String id = queue.removeFirst();
			Waypoint container = manager.getById(id);
			if (container == null) continue;
			if (container.getType() == Waypoint.Type.GROUP) {
				addNestedMembers(manager, manager.getGroupData(id), ids, queue);
			} else if (container.getType() == Waypoint.Type.FOLDER) {
				addNestedMembers(manager, manager.getFolderData(id), ids, queue);
			}
		}

		List<Waypoint> expanded = new ArrayList<>();
		for (Waypoint wp : manager.getInternal()) {
			if (wp != null && wp.getId() != null && ids.contains(wp.getId())) {
				expanded.add(wp);
			}
		}
		return expanded;
	}

	private static void addNestedMembers(WaypointManager manager, GroupData data, Set<String> ids, ArrayDeque<String> queue) {
		if (data == null) return;
		addNestedMemberIds(manager, data.getMemberIds(), ids, queue);
	}

	private static void addNestedMembers(WaypointManager manager, FolderData data, Set<String> ids, ArrayDeque<String> queue) {
		if (data == null) return;
		addNestedMemberIds(manager, data.getMemberIds(), ids, queue);
	}

	private static void addNestedMemberIds(WaypointManager manager, List<String> memberIds, Set<String> ids, ArrayDeque<String> queue) {
		for (String memberId : memberIds) {
			if (memberId == null || memberId.isBlank()) continue;
			if (!ids.add(memberId)) continue;
			Waypoint member = manager.getById(memberId);
			if (member != null && (member.getType() == Waypoint.Type.GROUP || member.getType() == Waypoint.Type.FOLDER)) {
				queue.add(memberId);
			}
		}
	}
}
