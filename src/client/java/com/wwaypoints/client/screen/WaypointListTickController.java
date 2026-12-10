package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;

final class WaypointListTickController {
	private WaypointListTickController() {
	}

	static void tick(WaypointListScreen screen, long now) {
		WaypointListDeleteActions.commitDue(screen, now);
		if (screen.refreshRequested) {
			screen.refreshRequested = false;
			screen.applySearchFilter();
			screen.rebuildList();
			screen.updateActionButtons();
		}
		if (screen.foldAnimationRebuildPending) {
			screen.foldAnimationRebuildPending = false;
			screen.rebuildList();
			screen.updateActionButtons();
		}
		maybeAutoSave(screen);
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
		screen.invitationButton.visible = !screen.mapEditorOnly && count > 0;
		screen.updateFolderToggleButtonState();
	}

	static void persistUndoHistoryForCurrentContext(WaypointListScreen screen) {
		WaypointUndoHistoryStore.persistCurrent(screen.undoStack, screen.redoStack);
	}

	private static void maybeRefreshLiveList(WaypointListScreen screen, long now) {
		if (!WaypointListLiveHash.isCheckDue(now, screen.nextLiveRefreshCheckAtMs)) {
			return;
		}
		screen.nextLiveRefreshCheckAtMs = WaypointListLiveHash.nextCheckAt(now);
		WaypointListLiveHash.RefreshDecision decision = WaypointListLiveHash.evaluateChecked(
			screen.liveRefreshHash,
			() -> WaypointListLiveHash.compute(WaypointsClient.waypointManager)
		);
		screen.liveRefreshHash = decision.liveRefreshHash();
		if (decision.refreshNeeded()) {
			if (screen.dirty || screen.draggingActive || screen.contextMenuOpen) {
				screen.refreshRequested = true;
			} else {
				screen.applySearchFilter();
				screen.rebuildList();
				screen.updateActionButtons();
			}
		}
		refreshEditAccess(screen);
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

	private static void maybeAutoSave(WaypointListScreen screen) {
		if (System.currentTimeMillis() - screen.lastDirtyAtMs < 250) {
			return;
		}
		flushPendingConfig(screen);
		if (!screen.dirty || screen.currentEditAnchor() == null) {
			return;
		}
		WaypointsClient.saveWaypoints();
		screen.dirty = false;
		screen.updateActionButtons();
	}

	static void flushPendingConfig(WaypointListScreen screen) {
		if (!screen.partyPersonalFolderColorDirty) return;
		WaypointsClient.saveConfig();
		screen.partyPersonalFolderColorDirty = false;
	}
}







