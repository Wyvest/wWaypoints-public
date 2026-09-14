package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

final class WaypointListVisibilityActions {
	private WaypointListVisibilityActions() {
	}

	static boolean isCurrentVisible(List<Waypoint> bulkSelection, EditCollection bulkCollection, Waypoint selected) {
		if (bulkSelection != null && !bulkSelection.isEmpty() && bulkCollection != null) {
			return bulkSelection.stream().noneMatch(WaypointListRules::isHiddenInList);
		}
		return selected == null || !WaypointListRules.isHiddenInList(selected);
	}

	static void setHidden(
		List<Waypoint> selection,
		boolean hidden,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		Consumer<String> showStatusToast,
		Runnable pushUndoState,
		Runnable persistFoldedGroupsForCurrentContext,
		Runnable persistFoldedFoldersForCurrentContext,
		Runnable markDirty,
		Runnable refreshWaypointsList,
		Runnable requestRefresh
	) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutateVisibility(
			WaypointsClient.waypointManager, selection);
		if (!permission.allowed()) {
			showStatusToast.accept(permission.reason());
			return;
		}
		boolean changed = false;
		for (Waypoint waypoint : selection) {
			if (!WaypointListRules.isHideableInList(waypoint)) continue;
			boolean curHidden = waypoint.isHidden();
			if (curHidden != hidden) {
				changed = true;
				break;
			}
		}
		if (!changed) {
			return;
		}

		pushUndoState.run();
		changed = false;
		boolean foldChanged = false;
		for (Waypoint waypoint : selection) {
			if (!WaypointListRules.isHideableInList(waypoint)) continue;
			if (hidden) {
				if (!waypoint.isHidden()) {
					waypoint.setHidden(true);
					changed = true;
				}
				if (waypoint.getType() == Waypoint.Type.GROUP) {
					if (!foldedGroupIds.contains(waypoint.getId())) {
						foldedGroupIds.add(waypoint.getId());
						foldChanged = true;
					}
				} else if (waypoint.getType() == Waypoint.Type.FOLDER) {
					if (!foldedFolderIds.contains(waypoint.getId())) {
						foldedFolderIds.add(waypoint.getId());
						foldChanged = true;
					}
				}
			} else {
				if (waypoint.isHidden()) {
					waypoint.setHidden(false);
					changed = true;
				}
				if (waypoint.getType() == Waypoint.Type.GROUP) {
					if (foldedGroupIds.remove(waypoint.getId())) {
						foldChanged = true;
					}
				} else if (waypoint.getType() == Waypoint.Type.FOLDER) {
					if (foldedFolderIds.remove(waypoint.getId())) {
						foldChanged = true;
					}
				}
			}
		}
		if (!changed && !foldChanged) {
			return;
		}
		if (foldChanged) {
			persistFoldedGroupsForCurrentContext.run();
			persistFoldedFoldersForCurrentContext.run();
		}
		markDirty.run();
		WaypointsClient.saveWaypoints();
		refreshWaypointsList.run();
		requestRefresh.run();
	}
}







