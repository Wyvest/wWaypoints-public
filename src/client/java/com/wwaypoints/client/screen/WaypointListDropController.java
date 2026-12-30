package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import java.util.List;
import net.minecraft.client.input.MouseButtonEvent;

final class WaypointListDropController {
	private WaypointListDropController() {
	}

	static DropTarget resolveFolderReorderTarget(WaypointListScreen screen, double mouseY) {
		return WaypointListHitGeometry.folderReorderTarget(
			mouseY, screen.folderIndicesInList(), screen.listEntries, screen::rowTopForIndex, screen.listRowHeight);
	}

	static DropTarget resolveDropTarget(WaypointListScreen screen, double mouseX, double mouseY) {
		if (screen.listEntries.isEmpty()) {
			return null;
		}
		if (screen.draggingActive && screen.dragSelectionHasFolder && screen.isRootScope()) {
			int topZone = screen.folderTopDropZonePx();
			if (!WaypointListHitGeometry.listContainsWithExtraTop(mouseX, mouseY, screen.listLeft, screen.listTop, screen.listWidth, screen.listHeight, topZone)) {
				return null;
			}
			DropTarget folderTarget = resolveFolderReorderTarget(screen, mouseY);
			if (folderTarget != null) {
				return folderTarget;
			}
		}
		if (!screen.isMouseOverList(mouseX, mouseY)) {
			return null;
		}
		List<Integer> folderIndices = (screen.draggingActive && screen.isRootScope() && !screen.dragSelectionHasFolder)
			? screen.folderIndicesInList()
			: List.of();
		ListEntry entry = screen.entryAt(mouseX, mouseY);
		if (entry == null && screen.draggingActive && screen.isRootScope() && !screen.dragSelectionHasFolder) {
			if (screen.isMouseInFolderSection(mouseY, folderIndices)) {
				DropTarget snapTarget = screen.resolveNearestFolderDropTarget(mouseY, folderIndices);
				if (snapTarget != null) {
					return snapTarget;
				}
			}
		}
		if (entry != null) {
			return WaypointListHitGeometry.visibleRowDropTarget(
				mouseY, screen.listEntries, screen.layoutRowTops, screen.layoutRowClipTops,
				screen.layoutRowClipBottoms, screen.layoutRowReveal, screen.listTop, screen.listHeight,
				screen.listRowHeight);
		}
		// If you're dragging into the empty area below the last row, treat it as a "drop to blank space"
		// (handled as a root-level drop), instead of snapping to the last entry (which can keep it in a folder/group).
		int lastIdx = screen.listEntries.size() - 1;
		if (lastIdx >= 0) {
			int lastRowTop = screen.rowTopForIndex(lastIdx);
			int lastRowBottom = lastRowTop + screen.listRowHeight;
			if (mouseY > lastRowBottom) {
				return null;
			}
		}
		return WaypointListHitGeometry.visibleRowDropTarget(
			mouseY, screen.listEntries, screen.layoutRowTops, screen.layoutRowClipTops,
			screen.layoutRowClipBottoms, screen.layoutRowReveal, screen.listTop, screen.listHeight,
			screen.listRowHeight);
	}

	static DropTarget resolveContainerBlockDropTarget(WaypointListScreen screen, ListEntry containerEntry, double mouseY) {
		return WaypointListHitGeometry.containerBlockDropTarget(
			containerEntry,
			mouseY,
			screen.listEntries,
			screen.layoutRowTops,
			screen.layoutRowClipTops,
			screen.layoutRowClipBottoms,
			screen.layoutRowReveal,
			screen.listTop,
			screen.listHeight,
			screen.listRowHeight
		);
	}

	static ResolvedDropTarget computeDropTarget(WaypointListScreen screen, double mouseX, double mouseY, boolean multiDragging) {
		DropTarget dropTarget = resolveDropTarget(screen, mouseX, mouseY);
		if (multiDragging && dropTarget != null && dropTarget.entry != null && dropTarget.entry.waypoint != null) {
			if (screen.dragSelectionIds.contains(dropTarget.entry.waypoint.getId())) {
				dropTarget = null;
			}
		}
		ListEntry hoveredContainer = resolveHoveredContainerEntry(screen, mouseX, mouseY);
		boolean customSort = screen.isCustomSortOrder();
		boolean inMoveIntoZone = hoveredContainer != null
			&& (!customSort || isMouseInContainerMoveIntoZone(screen, hoveredContainer, mouseX));

		DragIntentState dragState = dropTarget != null
			? resolveDragIntent(screen, dropTarget, mouseX, mouseY, multiDragging)
			: new DragIntentState(DragIntent.NONE, null, false, null, 0);
		DragIntentState containerState = hoveredContainer != null
			? resolveContainerHoverIntent(screen, hoveredContainer, mouseX, mouseY, multiDragging)
			: new DragIntentState(DragIntent.NONE, null, false, null, 0);

		boolean invalid = dragState.intent == DragIntent.INVALID || containerState.intent == DragIntent.INVALID;
		boolean greenActive = !invalid && inMoveIntoZone && containerState.intent == DragIntent.DROP_INTO;
		if (customSort && hoveredContainer != null && !greenActive) {
			DropTarget blockTarget = resolveContainerBlockDropTarget(screen, hoveredContainer, mouseY);
			if (blockTarget != null && (dropTarget == null
				|| blockTarget.entry != dropTarget.entry
				|| blockTarget.dropAfter != dropTarget.dropAfter)) {
				dropTarget = blockTarget;
				dragState = resolveDragIntent(screen, dropTarget, mouseX, mouseY, multiDragging);
				invalid = dragState.intent == DragIntent.INVALID || containerState.intent == DragIntent.INVALID;
				greenActive = !invalid && inMoveIntoZone && containerState.intent == DragIntent.DROP_INTO;
			}
		}
		DropMode mode;
		String invalidReason = containerState.invalidReason != null ? containerState.invalidReason : dragState.invalidReason;
		if (invalid) {
			mode = DropMode.INVALID;
		} else if (greenActive) {
			mode = DropMode.MOVE_INTO;
		} else if (dragState.intent == DragIntent.REORDER) {
			mode = DropMode.REORDER;
		} else {
			mode = DropMode.NONE;
		}

		DragIntentState effectiveState = effectiveDropState(dragState, containerState, greenActive);
		return new ResolvedDropTarget(mode, effectiveState.target, effectiveState.rowY,
			hoveredContainer, invalidReason, greenActive);
	}

	static DragIntentState effectiveDropState(
		DragIntentState rowState,
		DragIntentState containerState,
		boolean greenActive
	) {
		return greenActive ? containerState : rowState;
	}

	static DragIntentState resolveDragIntent(WaypointListScreen screen, DropTarget dropTarget, double mouseX, double mouseY, boolean multiDragging) {
		if (dropTarget == null || dropTarget.entry == null || dropTarget.entry.waypoint == null) {
			return new DragIntentState(DragIntent.NONE, dropTarget, false, null, 0);
		}
		if (screen.draggingEntry == null || screen.draggingEntry.waypoint == null) {
			return new DragIntentState(DragIntent.NONE, dropTarget, false, null, 0);
		}
		if (screen.draggingEntry.waypoint.getId().equals(dropTarget.entry.waypoint.getId())) {
			return new DragIntentState(DragIntent.NONE, dropTarget, false, null, 0);
		}
		int targetIndex = screen.listEntries.indexOf(dropTarget.entry);
		int rowY = targetIndex >= 0 ? screen.rowTopForIndex(targetIndex) : (int) Math.round(mouseY - screen.listRowHeight / 2.0);
		boolean headerTarget = dropTarget.entry.folderHeader || dropTarget.entry.groupHeader;
		boolean wantsMoveInto = headerTarget;
		if (headerTarget && screen.isCustomSortOrder()) {
			wantsMoveInto = isMouseInContainerMoveIntoZone(screen, dropTarget.entry, mouseX);
		}
		if (screen.dragSelectionHasFolder && dropTarget.entry.folderHeader && dropTarget.dropAfter && targetIndex >= 0) {
			int baseIndent = dropTarget.entry.indent;
			int endIndex = targetIndex;
			for (int i = targetIndex + 1; i < screen.listEntries.size(); i++) {
				ListEntry entry = screen.listEntries.get(i);
				if (entry == null || entry.indent <= baseIndent) {
					break;
				}
				endIndex = i;
			}
			rowY = screen.rowTopForIndex(endIndex);
		}
		if (screen.dragSelectionInvalid) {
			return new DragIntentState(DragIntent.INVALID, dropTarget, false, "Not allowed.", rowY);
		}
		boolean fixedDeathsTarget = screen.dragSelectionHasFolder
			&& WaypointListDragRules.isFixedDeathsFolder(dropTarget.entry, screen::isDeathsFolderId);
		if (screen.dragSelectionHasFolder) {
			if (dropTarget.entry.waypoint.getType() != Waypoint.Type.FOLDER) {
				return new DragIntentState(DragIntent.INVALID, dropTarget, false, "Folders can only move beside or into folders.", rowY);
			}
			if (multiDragging) wantsMoveInto = false;
		}
		if (dropTarget.entry.groupId != null && (screen.dragSelectionHasGroup || screen.dragSelectionHasFolder)) {
			return new DragIntentState(DragIntent.INVALID, dropTarget, false, "Groups cannot contain groups.", rowY);
		}
		if (!screen.dragSelectionHasFolder && dropTarget.entry.folderHeader && screen.isRootScope()) {
			if (screen.isMouseInFolderSection(mouseY, screen.folderIndicesInList())) {
				wantsMoveInto = true;
			} else if (!wantsMoveInto) {
				return new DragIntentState(DragIntent.INVALID, dropTarget, false, "Drop into the folder to move.", rowY);
			}
		}
		boolean moveIntoAllowed = wantsMoveInto && isMoveIntoAllowed(screen, dropTarget.entry, screen.draggingEntry.waypoint);
		boolean moveInto = wantsMoveInto && moveIntoAllowed;
		String invalidReason = dragDropInvalidReason(screen, dropTarget.entry, multiDragging);
		String reorderReason = WaypointListDragRules.reorderInvalidReason(
			screen.isCustomSortOrder(),
			moveInto,
			false,
			fixedDeathsTarget
		);
		if (invalidReason == null) {
			invalidReason = reorderReason;
		}
		DragIntent intent = invalidReason != null ? DragIntent.INVALID : DragIntent.REORDER;
		if (moveInto && invalidReason == null) {
			intent = DragIntent.DROP_INTO;
		}
		return new DragIntentState(intent, dropTarget, moveInto, invalidReason, rowY);
	}

	static boolean isMoveIntoAllowed(WaypointListScreen screen, ListEntry target, Waypoint dragged) {
		boolean shapeAllowed = WaypointListDragRules.moveIntoAllowed(
			target,
			dragged,
			screen.dragSelectionInvalid,
			screen.dragSelectionIds.size() > 1,
			screen.dragSelectionHasLeaf,
			screen.dragSelectionHasGroup,
			screen.dragSelectionHasFolder
		);
		if (!shapeAllowed || target == null || target.waypoint == null) return false;
		List<Waypoint> sources = dragSelectionWaypoints(screen);
		WaypointListMutationPolicy.Decision decision = target.folderHeader
			? WaypointListMutationPolicy.canMoveInto(WaypointsClient.waypointManager, sources, target.waypoint)
			: WaypointListMutationPolicy.canMove(WaypointsClient.waypointManager, sources, target.waypoint, false);
		return decision.allowed();
	}

	static String dragDropInvalidReason(WaypointListScreen screen, ListEntry dropTargetEntry, boolean multiDragging) {
		String permissionReason = sharedFolderPermissionReason(screen, dropTargetEntry);
		if (permissionReason != null) return permissionReason;
		return WaypointListDragRules.invalidDropReason(
			screen.dragSelectionInvalid,
			screen.dragSelectionHasFolder,
			dropTargetEntry,
			screen.draggingEntry,
			multiDragging,
			multiDragging ? screen.getMultiDragEntriesInListOrder() : List.of(),
			screen::isDeathsFolderId,
			screen::isHopliteFolderId,
			screen::isAllowedHopliteFolderMember,
			screen::isHopliteWaypoint
		);
	}

	static String sharedFolderPermissionReason(WaypointListScreen screen, ListEntry target) {
		var party = com.wwaypoints.client.sharing.PartySyncService.get().snapshot();
		boolean partyRootReorder = screen.dragSelectionHasFolder && screen.draggingEntry != null
			&& screen.draggingEntry.waypoint != null && party.present()
			&& party.localFolderId().equals(screen.draggingEntry.waypoint.getId());
		WaypointListMutationPolicy.Decision decision = WaypointListMutationPolicy.canMove(
			WaypointsClient.waypointManager,
			dragSelectionWaypoints(screen),
			target != null ? target.waypoint : null,
			partyRootReorder
		);
		return decision.reason();
	}

	private static List<Waypoint> dragSelectionWaypoints(WaypointListScreen screen) {
		List<ListEntry> entries = screen.dragSelectionIds.size() > 1
			? screen.getMultiDragEntriesInListOrder()
			: screen.draggingEntry != null ? List.of(screen.draggingEntry) : List.of();
		return entries.stream().filter(entry -> entry != null && entry.waypoint != null)
			.map(entry -> entry.waypoint).toList();
	}

	static void registerDropSuccess(WaypointListScreen screen, DragIntentState dragState, boolean multiDragging) {
		screen.lastDropSuccessAtMs = System.currentTimeMillis();
		screen.lastDropSuccessIds.clear();
		screen.lastDropSuccessIds.addAll(WaypointListDropFeedbackModel.successIds(dragState, multiDragging, screen.dragSelectionOrderedIds, screen.draggingEntry));
	}

	static void registerDropRejected(WaypointListScreen screen, ResolvedDropTarget resolved, DragIntentState dragState, boolean multiDragging) {
		if (resolved != null && (WaypointListDragRules.READ_ONLY_FOLDER_MESSAGE.equals(resolved.invalidReason)
			|| WaypointListDragRules.PARTY_HOST_ACCESS_MESSAGE.equals(resolved.invalidReason)
			|| com.wwaypoints.client.sharing.PartyPersonalFolderService.READ_ONLY_MESSAGE.equals(resolved.invalidReason)
			|| WaypointListDragRules.SORTED_REORDER_MESSAGE.equals(resolved.invalidReason)
			|| WaypointListDragRules.FIXED_DEATHS_FOLDER_MESSAGE.equals(resolved.invalidReason))) {
			screen.showStatusToast(resolved.invalidReason);
		}
		screen.lastDropRejectedAtMs = System.currentTimeMillis();
		screen.lastDropRejectedIds.clear();
		screen.lastDropRejectedIds.addAll(WaypointListDropFeedbackModel.rejectedIds(resolved, dragState, multiDragging, screen.dragSelectionOrderedIds, screen.draggingEntry));
	}

	static boolean isDragOutOfContainer(WaypointListScreen screen, double mouseX, int indent, boolean inContainer) {
		return WaypointListRules.isDragOutOfContainer(mouseX, screen.listLeft, screen.listInnerPadding, indent, inContainer);
	}

	static boolean isMouseInContainerMoveIntoZone(WaypointListScreen screen, ListEntry entry, double mouseX) {
		return WaypointListHitGeometry.containerMoveIntoZone(entry, mouseX, screen.listLeft, screen.listInnerPadding);
	}

	static ListEntry resolveHoveredContainerEntry(WaypointListScreen screen, double mouseX, double mouseY) {
		return WaypointListHitGeometry.hoveredContainerEntry(
			mouseX,
			mouseY,
			screen.listEntries,
			screen.layoutRowTops,
			screen.layoutRowClipTops,
			screen.layoutRowClipBottoms,
			screen.layoutRowReveal,
			screen.listLeft,
			screen.listTop,
			screen.listWidth,
			screen.listHeight,
			screen.listRowHeight
		);
	}

	static DragIntentState resolveContainerHoverIntent(WaypointListScreen screen, ListEntry containerEntry, double mouseX, double mouseY, boolean multiDragging) {
		if (containerEntry == null || containerEntry.waypoint == null) {
			return new DragIntentState(DragIntent.NONE, null, false, null, 0);
		}
		if (!containerEntry.folderHeader && !containerEntry.groupHeader) {
			return new DragIntentState(DragIntent.NONE, null, false, null, 0);
		}
		boolean alreadyInside = WaypointListDragRules.alreadyDirectlyInContainer(
			containerEntry,
			screen.dragSelectionGroupId,
			screen.dragSelectionFolderId
		);
		if (alreadyInside) {
			if (!screen.isCustomSortOrder()) {
				int index = screen.listEntries.indexOf(containerEntry);
				int rowY = index >= 0 ? screen.rowTopForIndex(index) : (int)Math.round(mouseY - screen.listRowHeight / 2.0);
				return new DragIntentState(DragIntent.INVALID, new DropTarget(containerEntry, false), false,
					WaypointListDragRules.SORTED_REORDER_MESSAGE, rowY);
			}
			return new DragIntentState(DragIntent.NONE, null, false, null, 0);
		}
		String invalidReason = dragDropInvalidReason(screen, containerEntry, multiDragging);
		boolean customSort = screen.isCustomSortOrder();
		if (customSort && !isMouseInContainerMoveIntoZone(screen, containerEntry, mouseX) && !screen.dragSelectionInvalid && invalidReason == null) {
			return new DragIntentState(DragIntent.NONE, null, false, null, 0);
		}
		DropTarget target = new DropTarget(containerEntry, false);
		Waypoint dragged = screen.draggingEntry != null ? screen.draggingEntry.waypoint : null;
		boolean moveIntoAllowed = isMoveIntoAllowed(screen, containerEntry, dragged);
		int index = screen.listEntries.indexOf(containerEntry);
		int rowY = index >= 0 ? screen.rowTopForIndex(index) : (int) Math.round(mouseY - screen.listRowHeight / 2.0);
		if (invalidReason != null || !moveIntoAllowed) {
			String reason = invalidReason != null ? invalidReason : "Not allowed.";
			return new DragIntentState(DragIntent.INVALID, target, false, reason, rowY);
		}
		return new DragIntentState(DragIntent.DROP_INTO, target, true, null, rowY);
	}

	static DragIntentState dragIntentState(ResolvedDropTarget resolved) {
		DropTarget target = resolved != null ? resolved.target : null;
		boolean moveInto = resolved != null && resolved.greenActive;
		DropMode mode = moveInto ? DropMode.MOVE_INTO : (resolved != null ? resolved.mode : DropMode.NONE);
		DragIntent intent = switch (mode) {
			case MOVE_INTO -> DragIntent.DROP_INTO;
			case REORDER -> DragIntent.REORDER;
			case INVALID -> DragIntent.INVALID;
			default -> DragIntent.NONE;
		};
		return new DragIntentState(
			intent,
			target,
			mode == DropMode.MOVE_INTO,
			resolved != null ? resolved.invalidReason : null,
			resolved != null ? resolved.rowY : 0
		);
	}

	static boolean applyResolvedListDrop(
		WaypointListScreen screen,
		MouseButtonEvent event,
		ResolvedDropTarget resolved,
		DragIntentState dragState,
		boolean multiDragging
	) {
		DropTarget target = resolved != null ? resolved.target : null;
		if (target != null) {
			warnForReorderIfNeeded(screen, dragState);
			return dragState.intent != DragIntent.INVALID && dragState.intent != DragIntent.NONE
				&& screen.handleDropMulti(screen.draggingEntry, target.entry, target.dropAfter, event.x(), event.y(), resolved.greenActive);
		}
		if (screen.isRootScope() && screen.isEmptyListSpaceDrop(event.x(), event.y())
			&& (screen.dragSelectionGroupId != null || screen.dragSelectionFolderId != null)) {
			boolean changed = screen.moveDragSelectionToRootFromContainer();
			if (!changed) {
				registerDropRejected(screen, null, null, multiDragging);
			}
			return changed;
		}
		if (WaypointListRules.shouldMoveUntargetedDropToRoot(
			screen.isContainerScope(),
			screen.isEmptyListSpaceDrop(event.x(), event.y()),
			screen.isMouseOverList(event.x(), event.y())
		)) {
			boolean changed = screen.moveDragSelectionToRootFromContainer();
			if (!changed) registerDropRejected(screen, null, null, multiDragging);
			return changed;
		}
		return applyUntargetedDrop(screen, event.x(), event.y(), multiDragging);
	}

	private static boolean applyUntargetedDrop(WaypointListScreen screen, double mouseX, double mouseY, boolean multiDragging) {
		boolean overList = screen.isMouseOverList(mouseX, mouseY);
		boolean pulledOut = screen.isDragOutOfContainer(mouseX, screen.dragSelectionMinIndent,
			screen.dragSelectionGroupId != null || screen.dragSelectionFolderId != null);
		boolean belowList = isBelowList(mouseX, mouseY, screen.listLeft, screen.listTop, screen.listWidth, screen.listHeight);
		if (!belowList && !acceptsUntargetedDrop(overList, pulledOut, mouseX, mouseY, screen.listLeft, screen.listTop, screen.listHeight)) return false;
		DropTarget target = screen.resolveEmptySpaceDropTargetForDrag();
		// Going after a nested row would put the drop inside that row's folder.
		if (target == null || belowList && target.entry.indent != 0) {
			return false;
		}
		DragIntentState state = resolveDragIntent(screen, target, 0.0, screen.listTop + screen.listHeight, multiDragging);
		// Outside the list no folder is under the pointer, so the last row must not receive the drop.
		if (!overList && state.intent == DragIntent.DROP_INTO) return false;
		warnForReorderIfNeeded(screen, state);
		return state.intent != DragIntent.INVALID && state.intent != DragIntent.NONE
			&& screen.handleDropMulti(screen.draggingEntry, target.entry, target.dropAfter, 0.0, screen.listTop + screen.listHeight, state.intent == DragIntent.DROP_INTO);
	}

	/** Dragging a row straight down past the end of the list puts it last. */
	static boolean isBelowList(double mouseX, double mouseY, int listLeft, int listTop, int listWidth, int listHeight) {
		return mouseX >= listLeft && mouseX <= listLeft + listWidth && mouseY > listTop + listHeight;
	}

	/**
	 * Any other drop without a target goes after the last root row, so it must start from a deliberate place:
	 * blank list space, or a row pulled out of its folder past the list's left edge.
	 */
	static boolean acceptsUntargetedDrop(boolean overList, boolean pulledOut, double mouseX, double mouseY,
		int listLeft, int listTop, int listHeight) {
		return overList || pulledOut && mouseX < listLeft && mouseY >= listTop && mouseY <= listTop + listHeight;
	}

	static void warnForReorderIfNeeded(WaypointListScreen screen, DragIntentState state) {
		if (state.intent == DragIntent.REORDER && !screen.dragSelectionHasFolder) {
			screen.warnSortOverrideIfNeeded();
		}
	}

	static boolean finishListDrag(WaypointListScreen screen, MouseButtonEvent event) {
		DropCompletion completion = DropCompletion.CONTINUE;
		if (screen.draggingActive) {
			completion = completeActiveListDrag(screen, event);
			screen.restoreDragCollapsedContainers();
		}
		screen.draggingEntry = null;
		screen.draggingActive = false;
		screen.clearDragSelection();
		screen.dragSortWarningShown = false;
		// Open only after release cleanup so returning cannot restore an active drag or repeat the move.
		if (completion == DropCompletion.PARTY_MEMBERSHIP) {
			MembershipOfferScreen.open(screen, MembershipOffer.PARTY, "This party is unpowered",
				"Nothing was moved. Your waypoints stay where they are until you try again.");
		}
		return completion != DropCompletion.CONTINUE;
	}

	private static DropCompletion completeActiveListDrag(WaypointListScreen screen, MouseButtonEvent event) {
		boolean multiDragging = screen.dragSelectionIds.size() > 1;
		if (screen.isDragEligibleForDimensionDrop() && screen.isDragOverDimensionButton(event.x(), event.y())) {
			WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(
				WaypointsClient.waypointManager, dragSelectionWaypoints(screen), true);
			if (!permission.allowed()) {
				screen.showStatusToast(permission.reason());
				registerDropRejected(screen, null, null, multiDragging);
				return DropCompletion.CONSUMED;
			}
			DimensionOption target = WaypointDimensionCopyService.dragDropConvertTarget(screen.menuDimension);
			if (target != null) {
				screen.copyWaypointToConvertedDimensionAndNavigate(screen.draggingEntry.waypoint, target);
			}
			return DropCompletion.CONSUMED;
		}
		if (screen.isBackDropTarget(event.x(), event.y())) {
			WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(
				WaypointsClient.waypointManager, dragSelectionWaypoints(screen), true);
			if (!permission.allowed()) {
				screen.showStatusToast(permission.reason());
				registerDropRejected(screen, null, null, multiDragging);
				return DropCompletion.CONSUMED;
			}
			boolean changed = WaypointListDragMoveOutActions.moveDragSelectionToParent(screen);
			if (changed) {
				registerDropSuccess(screen, null, multiDragging);
				screen.goBackNavigation();
			} else {
				registerDropRejected(screen, null, null, multiDragging);
			}
			return DropCompletion.CONSUMED;
		}
		screen.ensureLayoutCache();
		// Permissions can change through live sharing while the pointer is stationary.
		ResolvedDropTarget resolved = computeDropTarget(screen, event.x(), event.y(), multiDragging);
		DragIntentState dragState = dragIntentState(resolved);
		if (offersPartyMembership(screen, event, resolved)) return DropCompletion.PARTY_MEMBERSHIP;
		boolean changed = applyResolvedListDrop(screen, event, resolved, dragState, multiDragging);
		if (changed) {
			registerDropSuccess(screen, dragState, multiDragging);
		} else if (dragState.intent != DragIntent.NONE) {
			registerDropRejected(screen, resolved, dragState, multiDragging);
		}
		return DropCompletion.CONTINUE;
	}

	private static boolean offersPartyMembership(WaypointListScreen screen, MouseButtonEvent event, ResolvedDropTarget resolved) {
		if (resolved == null || resolved.mode != DropMode.INVALID || !PartyMembershipPrompt.visible()) return false;
		ListEntry target = resolved.containerEntry != null ? resolved.containerEntry
			: resolved.target != null ? resolved.target.entry : null;
		if (target == null || target.waypoint == null || !target.folderHeader) return false;
		var party = com.wwaypoints.client.sharing.PartySyncService.get();
		boolean targetsParty = target.waypoint.getId().equals(party.snapshot().localFolderId())
			|| party.transientWaypointIds().contains(target.waypoint.getId());
		boolean wantsMoveInto = !screen.isCustomSortOrder() || isMouseInContainerMoveIntoZone(screen, target, event.x())
			|| screen.isRootScope() && !screen.dragSelectionHasFolder;
		List<Waypoint> sources = dragSelectionWaypoints(screen);
		boolean validMove = wantsMoveInto && !sources.isEmpty() && WaypointListDragRules.moveIntoAllowed(target,
			screen.draggingEntry != null ? screen.draggingEntry.waypoint : null, screen.dragSelectionInvalid,
			screen.dragSelectionIds.size() > 1, screen.dragSelectionHasLeaf, screen.dragSelectionHasGroup, screen.dragSelectionHasFolder)
			&& sources.stream().allMatch(source -> WaypointsClient.waypointManager.canAddMemberToFolder(target.waypoint, source));
		return PartyMembershipPrompt.offerForDrop(true, targetsParty, validMove, resolved.invalidReason);
	}

	private enum DropCompletion { CONTINUE, CONSUMED, PARTY_MEMBERSHIP }
}







