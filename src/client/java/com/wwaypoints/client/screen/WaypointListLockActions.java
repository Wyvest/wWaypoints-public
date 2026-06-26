package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.List;

final class WaypointListLockActions {
	private WaypointListLockActions() {
	}

	static boolean isLockedIncludingContainers(Waypoint waypoint, WaypointManager manager) {
		if (waypoint == null) {
			return false;
		}
		return manager.isLockedIncludingContainers(waypoint);
	}

	static boolean anyLockedIncludingContainers(List<Waypoint> selection, WaypointManager manager) {
		if (selection == null || selection.isEmpty()) {
			return false;
		}
		for (Waypoint waypoint : selection) {
			if (isLockedIncludingContainers(waypoint, manager)) {
				return true;
			}
		}
		return false;
	}

	static boolean anyDirectlyLocked(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return false;
		}
		return selection.stream().anyMatch(w -> w != null && w.isLocked());
	}

	static void toggle(
		List<Waypoint> selection,
		WaypointManager manager,
		Runnable pushUndoState,
		Runnable rebuildList,
		Runnable updateActionButtons
	) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		List<Waypoint> effective = selection;
		if (effective.isEmpty()) {
			return;
		}
		pushUndoState.run();
		boolean lock = effective.stream().anyMatch(w -> w != null && !w.isLocked());
		for (Waypoint waypoint : effective) {
			if (waypoint == null) {
				continue;
			}
			waypoint.setLocked(lock);
			if (lock && waypoint.getType() == Waypoint.Type.CLUMP) {
				manager.setClumpOpen(waypoint.getId(), false);
			}
		}
		WaypointsClient.saveWaypoints();
		rebuildList.run();
		updateActionButtons.run();
	}
}







