package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

final class WaypointListContainerActions {
	private WaypointListContainerActions() {
	}

	static void removeFromGroup(
		String groupId,
		List<Waypoint> selection,
		WaypointManager manager,
		Consumer<String> showStatusToast,
		Runnable pushUndoState,
		Runnable applySearchFilter,
		Runnable clearMultiSelection,
		Runnable rebuildList,
		Runnable updateActionButtons
	) {
		if (groupId == null || selection.isEmpty()) {
			return;
		}
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(manager, selection, true);
		if (!permission.allowed()) {
			showStatusToast.accept(permission.reason());
			return;
		}
		pushUndoState.run();
		for (Waypoint waypoint : selection) {
			manager.removeWaypointFromGroup(waypoint.getId());
		}
		finishContainerRemoval(applySearchFilter, clearMultiSelection, rebuildList, updateActionButtons);
	}

	static void removeFromFolder(
		String folderId,
		List<Waypoint> selection,
		WaypointManager manager,
		Predicate<String> isDeathsFolderId,
		Consumer<String> showStatusToast,
		Runnable pushUndoState,
		Runnable applySearchFilter,
		Runnable clearMultiSelection,
		Runnable rebuildList,
		Runnable updateActionButtons
	) {
		if (folderId == null || selection.isEmpty()) {
			return;
		}
		if (isDeathsFolderId.test(folderId)) {
			showStatusToast.accept("The Deaths folder is separate.");
			return;
		}
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(manager, selection, true);
		if (!permission.allowed()) {
			showStatusToast.accept(permission.reason());
			return;
		}
		pushUndoState.run();
		for (Waypoint waypoint : selection) {
			manager.removeWaypointFromFolder(waypoint.getId());
		}
		finishContainerRemoval(applySearchFilter, clearMultiSelection, rebuildList, updateActionButtons);
	}

	private static void finishContainerRemoval(
		Runnable applySearchFilter,
		Runnable clearMultiSelection,
		Runnable rebuildList,
		Runnable updateActionButtons
	) {
		WaypointsClient.saveWaypoints();
		applySearchFilter.run();
		clearMultiSelection.run();
		rebuildList.run();
		updateActionButtons.run();
	}
}







