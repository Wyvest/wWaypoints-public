package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

final class WaypointMultiActionService {
	private WaypointMultiActionService() {
	}

	static String commonGroupId(List<Waypoint> selection, WaypointManager manager) {
		String groupId = null;
		for (Waypoint waypoint : selection) {
			String current = manager.getGroupIdForWaypoint(waypoint.getId());
			if (current == null) {
				return null;
			}
			if (groupId == null) {
				groupId = current;
			} else if (!groupId.equals(current)) {
				return null;
			}
		}
		return groupId;
	}

	static String commonFolderId(List<Waypoint> selection, WaypointManager manager) {
		String folderId = null;
		for (Waypoint waypoint : selection) {
			String current = manager.getFolderIdForWaypoint(waypoint.getId());
			if (current == null) {
				return null;
			}
			if (folderId == null) {
				folderId = current;
			} else if (!folderId.equals(current)) {
				return null;
			}
		}
		return folderId;
	}

	static List<MultiAction> availableActions(List<Waypoint> selection) {
		if (selection.isEmpty()) {
			return List.of();
		}
		if (selection.stream().anyMatch(w -> w != null && w.isDeathWaypoint())) {
			return List.of();
		}
		boolean allNormal = true;
		boolean allNormalOrClump = true;
		for (Waypoint waypoint : selection) {
			if (waypoint.getType() != Waypoint.Type.NORMAL) {
				allNormal = false;
			}
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) {
				allNormalOrClump = false;
			}
		}
		List<MultiAction> actions = new ArrayList<>();
		if (selection.size() == 2 && allNormal && closeEnoughToConnect(selection.get(0), selection.get(1))) {
			actions.add(MultiAction.CONNECT);
		}
		if (selection.size() >= 2 && allNormalOrClump) {
			actions.add(MultiAction.GROUP);
		}
		return actions;
	}

	private static boolean closeEnoughToConnect(Waypoint aWaypoint, Waypoint bWaypoint) {
		BlockPos a = aWaypoint.getPosition();
		BlockPos b = bWaypoint.getPosition();
		int dx = a.getX() - b.getX();
		int dy = a.getY() - b.getY();
		int dz = a.getZ() - b.getZ();
		long distSq = (long) dx * (long) dx + (long) dy * (long) dy + (long) dz * (long) dz;
		return distSq <= 32L * 32L;
	}
}
