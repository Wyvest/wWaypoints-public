package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.List;
import java.util.function.Consumer;

final class WaypointListLockActions {
	private WaypointListLockActions() {
	}

	static boolean isLockedIncludingContainers(Waypoint waypoint, WaypointManager manager) {
		if (waypoint == null) {
			return false;
		}
		if (!com.wwaypoints.client.sharing.WaypointSharingService.get().canEditWaypoint(waypoint)) return true;
		if (!com.wwaypoints.client.sharing.PartyPersonalFolderService.canEditCurrentFolderMetadata(manager, waypoint)) return true;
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
		return selection.stream().anyMatch(w -> lockable(w) && w.isLocked());
	}

	static boolean lockable(Waypoint waypoint) {
		return waypoint != null && !SharedFolderVisuals.isSharedFolder(waypoint)
			&& !com.wwaypoints.client.sharing.PartyPersonalFolderService.isCurrentPartyPersonalFolder(
				WaypointsClient.waypointManager, waypoint);
	}

	static void toggle(
		List<Waypoint> selection,
		WaypointManager manager,
		Consumer<String> showStatusToast,
		Runnable pushUndoState,
		Runnable rebuildList,
		Runnable updateActionButtons
	) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(manager, selection, true);
		if (!permission.allowed()) {
			showStatusToast.accept(permission.reason());
			return;
		}
		List<Waypoint> effective = selection.stream().filter(WaypointListLockActions::lockable).toList();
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







