package com.wwaypoints.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WaypointClipboardSelectionService {
	private WaypointClipboardSelectionService() {
	}

	public static Payload buildPayload(
		List<Waypoint> selection,
		List<Waypoint> allWaypoints,
		Map<String, ClumpData> clumps,
		Map<String, GroupData> groups,
		Map<String, FolderData> folders
	) {
		Set<String> ids = expandSelectionIds(selection, allWaypoints, groups, folders);
		if (ids.isEmpty()) {
			return null;
		}
		List<Waypoint> ordered = new ArrayList<>();
		if (allWaypoints != null) {
			for (Waypoint waypoint : allWaypoints) {
				if (waypoint != null && ids.contains(waypoint.getId())) {
					ordered.add(waypoint);
				}
			}
		}
		String json = WaypointClipboard.toClipboardJson(ordered, clumps, groups, folders);
		return json == null || json.isBlank() ? null : new Payload(json, Set.copyOf(ids), ordered.size());
	}

	public static Set<String> expandSelectionIds(
		List<Waypoint> selection,
		List<Waypoint> allWaypoints,
		Map<String, GroupData> groups,
		Map<String, FolderData> folders
	) {
		Set<String> ids = new HashSet<>();
		if (selection == null || selection.isEmpty()) {
			return ids;
		}
		Map<String, Waypoint> byId = new java.util.HashMap<>();
		if (allWaypoints != null) {
			for (Waypoint waypoint : allWaypoints) {
				if (waypoint != null && waypoint.getId() != null) {
					byId.put(waypoint.getId(), waypoint);
				}
			}
		}
		ArrayDeque<String> containers = new ArrayDeque<>();
		for (Waypoint waypoint : selection) {
			addWaypoint(waypoint, ids, containers);
		}
		while (!containers.isEmpty()) {
			String containerId = containers.removeFirst();
			Waypoint container = byId.get(containerId);
			if (container == null) {
				continue;
			}
			List<String> memberIds = membersOf(container, groups, folders);
			for (String memberId : memberIds) {
				if (memberId == null || memberId.isBlank() || !ids.add(memberId)) {
					continue;
				}
				Waypoint member = byId.get(memberId);
				if (isContainer(member)) {
					containers.add(memberId);
				}
			}
		}
		return ids;
	}

	private static void addWaypoint(Waypoint waypoint, Set<String> ids, ArrayDeque<String> containers) {
		if (waypoint == null || waypoint.getId() == null || !ids.add(waypoint.getId())) {
			return;
		}
		if (isContainer(waypoint)) {
			containers.add(waypoint.getId());
		}
	}

	private static List<String> membersOf(
		Waypoint container,
		Map<String, GroupData> groups,
		Map<String, FolderData> folders
	) {
		if (container.getType() == Waypoint.Type.GROUP) {
			GroupData group = groups != null ? groups.get(container.getId()) : null;
			return group != null ? group.getMemberIds() : List.of();
		}
		if (container.getType() == Waypoint.Type.FOLDER) {
			FolderData folder = folders != null ? folders.get(container.getId()) : null;
			return folder != null ? folder.getMemberIds() : List.of();
		}
		return List.of();
	}

	private static boolean isContainer(Waypoint waypoint) {
		return waypoint != null
			&& (waypoint.getType() == Waypoint.Type.GROUP || waypoint.getType() == Waypoint.Type.FOLDER);
	}

	public record Payload(String json, Set<String> ids, int count) {
	}
}
