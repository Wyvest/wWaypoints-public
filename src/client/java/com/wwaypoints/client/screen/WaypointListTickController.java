package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFileEdit;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.sharing.PartyPersonalFolderService;
import com.wwaypoints.client.sharing.WaypointSharingService;

import java.util.List;

final class WaypointListTickController {
	private WaypointListTickController() {
	}

	static void tick(WaypointListScreen screen, long now) {
		WaypointListNavigationActions.resetIfContextChanged(screen);
		WaypointListDeleteActions.commitDue(screen, now);
		if (screen.pendingEdit != null && screen.pendingEdit.due(now)) {
			flushPendingEdits(screen);
			screen.updateActionButtons();
		}
		refreshCreateCoordHintsFromPlayer(screen);
		maybeRefreshLiveList(screen, now);
		refreshInvitationButton(screen);
		WaypointPartyFolderActions.updateButton(screen);
		if (screen.sharedFolderEditor != null) screen.sharedFolderEditor.refreshRoster();
	}

	private static void refreshInvitationButton(WaypointListScreen screen) {
		if (screen.invitationButton == null) return;
		boolean outdated = com.wwaypoints.client.sharing.SharingAvailability.outdated();
		int count = outdated ? 0 : screen.currentInvitationCount();
		int incomingCount = outdated ? 0 : screen.currentIncomingInvitationCount();
		if (count == screen.renderedInvitationCount && incomingCount == screen.renderedIncomingInvitationCount) return;
		screen.renderedInvitationCount = count;
		screen.renderedIncomingInvitationCount = incomingCount;
		WidgetVisibility.set(screen.invitationButton, !screen.mapEditorOnly && count > 0);
		screen.updateFolderToggleButtonState();
	}

	static boolean refreshIfSelectionReplaced(WaypointListScreen screen) {
		if (WaypointListNavigationActions.resetIfContextChanged(screen)) return true;
		if (!hasStaleRows(screen)) return false;
		maybeRefreshLiveList(screen, System.currentTimeMillis());
		return true;
	}

	private static boolean hasStaleRows(WaypointListScreen screen) {
		return hasStaleRows(WaypointsClient.waypointManager, screen.selected, screen.draggingEntry);
	}

	static boolean hasStaleRows(WaypointManager manager, Waypoint selected, ListEntry drag) {
		return replaced(manager, selected) || (drag != null && replaced(manager, drag.waypoint));
	}

	private static boolean replaced(WaypointManager manager, Waypoint waypoint) {
		return waypoint != null && manager.getById(waypoint.getId()) != waypoint;
	}

	private static void maybeRefreshLiveList(WaypointListScreen screen, long now) {
		boolean stale = hasStaleRows(screen);
		boolean due = WaypointListLiveHash.isCheckDue(now, screen.nextLiveRefreshCheckAtMs);
		if (!stale && !screen.refreshRequested && !due) return;

		screen.nextLiveRefreshCheckAtMs = WaypointListLiveHash.nextCheckAt(now);
		WaypointListCoordinateDraft.Draft coordinateDraft = WaypointListCoordinateDraft.capture(screen);
		if (!stale) refreshEditAccess(screen);
		boolean navigationReloaded = screen.navState != null
			&& screen.navState != WaypointsClient.getWaypointMenuNavigationForCurrentContext();
		if (!stale && !navigationReloaded) {
			if (screen.pendingEdit != null || screen.draggingActive || screen.contextMenuOpen) return;
			if (!screen.refreshRequested) {
				WaypointListLiveHash.RefreshDecision decision = WaypointListLiveHash.evaluateChecked(
					screen.liveRefreshHash, () -> WaypointListLiveHash.compute(WaypointsClient.waypointManager));
				screen.liveRefreshHash = decision.liveRefreshHash();
				if (!decision.refreshNeeded()) return;
			}
		} else {
			// A replaced manager invalidates row references even if the IDs and values are identical.
			screen.searchEditIds.clear();
			WaypointListNavigationActions.reloadNavigation(screen);
		}

		screen.refreshRequested = false;
		screen.applySearchFilter();
		screen.rebuildList();
		if (stale || navigationReloaded) WaypointListSelectionController.reconcileVisibleSelection(screen);
		WaypointListCoordinateDraft.restore(screen, coordinateDraft);
		screen.updateActionButtons();
	}

	/**
	 * Re-applies the lock rules when shared-folder access changes live (an owner promotes this
	 * player to editor or demotes them to viewer), so an open editor unlocks or locks at once.
	 */
	private static void refreshEditAccess(WaypointListScreen screen) {
		long stamp = WaypointListViewStamp.editAccess(screen.listEntries, WaypointListViewStamp::marker, screen.isCurrentEditLocked());
		if (stamp == screen.editAccessStamp) return;
		boolean first = screen.editAccessStamp == Long.MIN_VALUE;
		screen.editAccessStamp = stamp;
		if (!first) screen.updateActionButtons();
	}

	private static void refreshCreateCoordHintsFromPlayer(WaypointListScreen screen) {
		if (screen.selected != null || !screen.createHintsActive) {
			return;
		}
		if (screen.client() == null || screen.client().player == null) {
			return;
		}
		screen.applyCreateCoordHints(WaypointsClient.standingWaypointPos(screen.client().player));
	}

	// The edit belongs to the live manager, even after the user selects a different row.
	record PendingEdit(WaypointUndoHistoryStore.Context context, long saveSequence, long editedAtMs) {
		boolean due(long now) {
			return now - editedAtMs >= 250L;
		}

		boolean needsSave(WaypointUndoHistoryStore.Context current, long currentSequence) {
			return saveSequence == currentSequence && context.equals(current);
		}
	}

	static void markDirty(WaypointListScreen screen) {
		WaypointFileEdit.notePendingEdit();
		screen.pendingEdit = new PendingEdit(WaypointUndoHistoryStore.currentContext(),
			WaypointsClient.waypointSaveSequence(), System.currentTimeMillis());
		List<Waypoint> edited = screen.isBulkEditActive() ? screen.currentBulkEditSelection()
			: screen.selected != null ? List.of(screen.selected) : List.of();
		screen.partyPersonalFolderColorDirty |= PartyPersonalFolderService.rememberEditedColor(
			WaypointsClient.waypointManager, WaypointsClient.getConfig(), edited
		);
		WaypointSharingService.get().onLocalWaypointsChanged();
	}

	static void flushPendingEdits(WaypointListScreen screen) {
		PendingEdit pending = screen.pendingEdit;
		if (pending == null) return;
		if (screen.partyPersonalFolderColorDirty) {
			WaypointsClient.saveConfig();
			screen.partyPersonalFolderColorDirty = false;
		}
		if (pending.needsSave(WaypointUndoHistoryStore.currentContext(), WaypointsClient.waypointSaveSequence())) {
			WaypointsClient.saveWaypoints();
		}
		screen.pendingEdit = null;
	}
}
