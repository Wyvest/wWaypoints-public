package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class WaypointListDeleteActions {
	private static final long DELETE_ANIMATION_MS = 160L;

	private WaypointListDeleteActions() {
	}

	static void commitDue(WaypointListScreen screen, long now) {
		if (screen.pendingDeleteCommitAtMs > 0L && now >= screen.pendingDeleteCommitAtMs) {
			screen.pendingDeleteCommitAtMs = 0L;
			screen.deleteAnimStartAtMs.clear();
			List<Waypoint> toDelete = screen.pendingDeleteSelection;
			screen.pendingDeleteSelection = null;
			if (toDelete != null && !toDelete.isEmpty()) {
				deleteSelectionInternal(screen, toDelete);
			}
		}
	}

	static void beginDeleteAnimation(WaypointListScreen screen, List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		if (screen.pendingDeleteCommitAtMs > 0L && screen.pendingDeleteSelection != null && !screen.pendingDeleteSelection.isEmpty()) {
			deleteSelectionInternal(screen, screen.pendingDeleteSelection);
			screen.pendingDeleteSelection = null;
			screen.pendingDeleteCommitAtMs = 0L;
			screen.deleteAnimStartAtMs.clear();
		}
		if (!UiAnimations.enabled()) {
			deleteSelectionInternal(screen, selection);
			screen.pendingDeleteSelection = null;
			screen.pendingDeleteCommitAtMs = 0L;
			screen.deleteAnimStartAtMs.clear();
			return;
		}

		long now = System.currentTimeMillis();
		screen.pendingDeleteSelection = selection;
		screen.pendingDeleteCommitAtMs = now + DELETE_ANIMATION_MS;
		screen.deleteAnimStartAtMs.clear();
		for (Waypoint wp : selection) {
			if (wp != null && wp.getId() != null && !wp.getId().isBlank()) {
				screen.deleteAnimStartAtMs.put(wp.getId(), now);
			}
		}
		screen.blockUiInputForMs(DELETE_ANIMATION_MS);
	}

	static void deleteSelection(WaypointListScreen screen, Supplier<Minecraft> minecraft, List<Waypoint> selection) {
		if (WaypointPartyFolderActions.handleDeletion(screen, selection)) return;
		if (selection.isEmpty()) {
			return;
		}
		List<Waypoint> expanded = expandSelectionForDeletion(selection);
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(
			WaypointsClient.waypointManager, expanded, true);
		if (!permission.allowed()) {
			screen.showStatusToast(permission.reason());
			return;
		}
		boolean hasLocked = hasLockedForDeletion(expanded);
		Minecraft client = minecraft.get();
		if (hasLocked && client != null) {
			ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen,
				lockedDeleteTitle(selection),
				lockedDeleteMessage(selection),
				confirmed -> {
				if (confirmed) {
					beginDeleteAnimation(screen, expanded);
				}
			}));
			return;
		}
		beginDeleteAnimation(screen, expanded);
	}

	static void confirmDeleteSelection(WaypointListScreen screen, Supplier<Minecraft> minecraft, List<Waypoint> selection) {
		if (WaypointPartyFolderActions.handleDeletion(screen, selection)) return;
		Minecraft client = minecraft.get();
		if (selection == null || selection.isEmpty() || client == null) {
			return;
		}
		List<Waypoint> expanded = expandSelectionForDeletion(selection);
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(
			WaypointsClient.waypointManager, expanded, true);
		if (!permission.allowed()) {
			screen.showStatusToast(permission.reason());
			return;
		}
		boolean hasLocked = hasLockedForDeletion(expanded);
		String title = selection.size() == 1 ? "Delete waypoint?" : ("Delete " + selection.size() + " selected?");
		String msg = hasLocked
			? lockedDeleteMessage(selection).getString()
			: "You can undo with Ctrl+Z.";
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal(title), Component.literal(msg), confirmed -> {
			if (confirmed) {
				beginDeleteAnimation(screen, expanded);
			}
		}));
	}

	static void clearUnlocked(WaypointListScreen screen, Supplier<Minecraft> minecraft) {
		Minecraft client = minecraft.get();
		if (client == null) {
			return;
		}
		Component title = Component.literal("Delete all unlocked waypoints?");
		Component desc = Component.literal("You can undo with Ctrl+Z.");
		StyledConfirmPopupScreen confirm = new StyledConfirmPopupScreen(screen, title, desc, confirmed -> {
			if (confirmed) {
				screen.pushUndoState();
				WaypointsClient.waypointManager.clearUnlocked();
				WaypointsClient.saveWaypoints();
				screen.enterCreateMode(true);
				screen.applySearchFilter();
				screen.rebuildList();
				screen.updateActionButtons();
			}
		});
		ScreenPopupHost.open(screen, confirm);
	}

	static void clearUnlockedNow(WaypointListScreen screen) {
		if (screen == null) {
			return;
		}
		screen.pushUndoState();
		WaypointsClient.waypointManager.clearUnlocked();
		WaypointsClient.saveWaypoints();
		screen.enterCreateMode(true);
		screen.applySearchFilter();
		screen.rebuildList();
		screen.updateActionButtons();
	}

	static List<Waypoint> expandSelectionForDeletion(List<Waypoint> selection) {
		return WaypointDeletionSelectionService.expandSelectionForDeletion(selection, WaypointsClient.waypointManager);
	}

	static boolean hasLockedForDeletion(List<Waypoint> selection) {
		return WaypointListLockActions.anyLockedIncludingContainers(selection, WaypointsClient.waypointManager);
	}

	private static Component lockedDeleteTitle(List<Waypoint> selection) {
		return Component.literal(selection != null && selection.size() == 1 ? "Delete locked waypoint?" : "Delete locked waypoints?");
	}

	private static Component lockedDeleteMessage(List<Waypoint> selection) {
		if (selection != null && selection.size() == 1) {
			Waypoint waypoint = selection.get(0);
			Waypoint owner = WaypointsClient.waypointManager.lockedContainerFor(waypoint);
			if (owner != null && owner != waypoint && owner.getType() != Waypoint.Type.NORMAL && owner.getType() != Waypoint.Type.CLUMP) {
				String type = owner.getType() == Waypoint.Type.FOLDER ? "folder" : "group";
				return Component.literal("This waypoint is inside a locked " + type + ". Are you sure that you want to delete it? You can undo with Ctrl+Z.");
			}
			if (waypoint != null && waypoint.getType() == Waypoint.Type.FOLDER) {
				return Component.literal("This folder is locked. Are you sure that you want to delete it? You can undo with Ctrl+Z.");
			}
			if (waypoint != null && waypoint.getType() == Waypoint.Type.GROUP) {
				return Component.literal("This group is locked. Are you sure that you want to delete it? You can undo with Ctrl+Z.");
			}
			return Component.literal("This waypoint is locked. Are you sure that you want to delete it? You can undo with Ctrl+Z.");
		}
		return Component.literal("Your selection includes locked waypoints. Are you sure that you want to delete them? You can undo with Ctrl+Z.");
	}

	static RowAnimationState rowAnimationState(
		long pendingDeleteCommitAtMs,
		Map<String, Long> deleteAnimStartAtMs,
		Waypoint waypoint,
		long nowMs
	) {
		Long deleteStart = pendingDeleteCommitAtMs > 0L && waypoint != null ? deleteAnimStartAtMs.get(waypoint.getId()) : null;
		if (deleteStart == null) {
			return RowAnimationState.NONE;
		}
		float t = (nowMs - deleteStart) / 160.0f;
		t = Mth.clamp(t, 0.0f, 1.0f);
		float deleteEase = UiAnimations.easeInCubic(t);
		float deleteScale = 1.0f - (0.08f * deleteEase);
		int overlayAlpha = ColorUtil.clampChannel(Math.round(210.0f * deleteEase));
		int deleteOverlay = (overlayAlpha << 24) | 0x101010;
		return new RowAnimationState(true, deleteScale, deleteOverlay);
	}

	static void flushPendingDeleteAnimation(WaypointListScreen screen) {
		if (screen.pendingDeleteSelection == null || screen.pendingDeleteSelection.isEmpty()) {
			screen.pendingDeleteCommitAtMs = 0L;
			screen.deleteAnimStartAtMs.clear();
			screen.pendingDeleteSelection = null;
			return;
		}
		List<Waypoint> toDelete = screen.pendingDeleteSelection;
		screen.pendingDeleteSelection = null;
		screen.pendingDeleteCommitAtMs = 0L;
		screen.deleteAnimStartAtMs.clear();
		deleteSelectionInternal(screen, toDelete);
	}

	static void deleteSelectionInternal(WaypointListScreen screen, List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		List<Waypoint> effective = selection;
		if (effective.isEmpty()) {
			return;
		}
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(
			WaypointsClient.waypointManager, effective, true);
		if (!permission.allowed()) {
			screen.showStatusToast(permission.reason());
			return;
		}
		screen.pushUndoState();
		boolean removedSelected = screen.selected != null && effective.stream().anyMatch(w -> w.getId().equals(screen.selected.getId()));
		for (Waypoint waypoint : effective) {
			WaypointsClient.waypointManager.removeWaypoint(waypoint);
		}
		WaypointsClient.saveWaypoints();
		screen.applySearchFilter();
		screen.clearMultiSelection();
		screen.rebuildList();
		screen.updateActionButtons();
		if (removedSelected) {
			screen.enterCreateMode(true);
		}
	}

	static final class RowAnimationState {
		static final RowAnimationState NONE = new RowAnimationState(false, 1.0f, 0);

		private final boolean deleting;
		private final float scale;
		private final int overlayArgb;

		private RowAnimationState(boolean deleting, float scale, int overlayArgb) {
			this.deleting = deleting;
			this.scale = scale;
			this.overlayArgb = overlayArgb;
		}

		boolean deleting() {
			return deleting;
		}

		float scale() {
			return scale;
		}

		int overlayArgb() {
			return overlayArgb;
		}
	}
}







