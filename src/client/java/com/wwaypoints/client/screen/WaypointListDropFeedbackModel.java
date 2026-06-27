package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

final class WaypointListDropFeedbackModel {
	private WaypointListDropFeedbackModel() {
	}

	static List<String> successIds(DragIntentState dragState, boolean multiDragging, Collection<String> dragSelectionOrderedIds, ListEntry draggingEntry) {
		if (dragState != null && dragState.intent == DragIntent.DROP_INTO && dragState.target != null && dragState.target.entry != null) {
			ListEntry targetEntry = dragState.target.entry;
			if (targetEntry.waypoint != null && targetEntry.waypoint.getId() != null) {
				return List.of(targetEntry.waypoint.getId());
			}
			return List.of();
		}
		return activeDragIds(multiDragging, dragSelectionOrderedIds, draggingEntry);
	}

	static List<String> rejectedIds(ResolvedDropTarget resolved, DragIntentState dragState, boolean multiDragging, Collection<String> dragSelectionOrderedIds, ListEntry draggingEntry) {
		if (resolved != null && resolved.containerEntry != null && (resolved.mode == DropMode.INVALID || resolved.greenActive)) {
			ListEntry containerEntry = resolved.containerEntry;
			if (containerEntry.waypoint != null && containerEntry.waypoint.getId() != null) {
				return List.of(containerEntry.waypoint.getId());
			}
		}
		if (dragState != null && dragState.target != null && dragState.target.entry != null) {
			ListEntry targetEntry = dragState.target.entry;
			if (targetEntry.waypoint != null && targetEntry.waypoint.getId() != null) {
				return List.of(targetEntry.waypoint.getId());
			}
		}
		return activeDragIds(multiDragging, dragSelectionOrderedIds, draggingEntry);
	}

	static RenderState renderState(ResolvedDropTarget resolved, boolean sortAllowsPrecision, boolean dragSelectionHasFolder, boolean rootScope) {
		DropTarget dropTarget = resolved != null ? resolved.target : null;
		ListEntry hoveredContainer = resolved != null ? resolved.containerEntry : null;
		boolean reorderAllowedBySort = sortAllowsPrecision || (dragSelectionHasFolder && rootScope);
		boolean sortedMode = !sortAllowsPrecision;
		boolean greenActive = resolved != null && resolved.greenActive;
		DropMode dropMode = greenActive ? DropMode.MOVE_INTO : (resolved != null ? resolved.mode : DropMode.NONE);
		ListEntry dropTargetEntry = dropTarget != null ? dropTarget.entry : null;
		ListEntry blockTargetEntry = hoveredContainer != null ? hoveredContainer : dropTargetEntry;
		boolean targetIsContainer = blockTargetEntry != null && (blockTargetEntry.folderHeader || blockTargetEntry.groupHeader);
		boolean showInvalid = dropMode == DropMode.INVALID;
		boolean showDropInto = greenActive;
		boolean showDropIntoIntentOnly = showDropInto && sortedMode;
		boolean blockInvalid = showInvalid && targetIsContainer;
		boolean blockMoveInto = !blockInvalid && showDropInto && targetIsContainer;
		boolean blockHighlightActive = blockInvalid || blockMoveInto;
		boolean showPreciseInvalid = sortAllowsPrecision && showInvalid && targetIsContainer && !blockHighlightActive;
		boolean showPreciseMoveInto = sortAllowsPrecision && showDropInto && targetIsContainer && !blockHighlightActive;
		boolean showMoveIntoLine = sortAllowsPrecision && showDropInto && dropTargetEntry != null && !blockInvalid;
		boolean showInsertionLine = (
			dropMode == DropMode.REORDER
				&& dropTargetEntry != null
				&& reorderAllowedBySort
				&& !blockInvalid
				&& (!blockHighlightActive || sortAllowsPrecision)
		) || showMoveIntoLine;
		return new RenderState(
			dropTarget,
			dropTargetEntry,
			blockTargetEntry,
			showInvalid,
			showDropInto,
			showDropIntoIntentOnly,
			blockInvalid,
			blockHighlightActive,
			showPreciseInvalid,
			showPreciseMoveInto,
			showMoveIntoLine,
			showInsertionLine
		);
	}

	private static List<String> activeDragIds(boolean multiDragging, Collection<String> dragSelectionOrderedIds, ListEntry draggingEntry) {
		if (multiDragging) {
			if (dragSelectionOrderedIds == null || dragSelectionOrderedIds.isEmpty()) {
				return List.of();
			}
			List<String> ids = new ArrayList<>();
			for (String id : dragSelectionOrderedIds) {
				if (id != null) {
					ids.add(id);
				}
			}
			return ids;
		}
		if (draggingEntry != null && draggingEntry.waypoint != null && draggingEntry.waypoint.getId() != null) {
			return List.of(draggingEntry.waypoint.getId());
		}
		return List.of();
	}

	record RenderState(
		DropTarget dropTarget,
		ListEntry dropTargetEntry,
		ListEntry blockTargetEntry,
		boolean showInvalid,
		boolean showDropInto,
		boolean showDropIntoIntentOnly,
		boolean blockInvalid,
		boolean blockHighlightActive,
		boolean showPreciseInvalid,
		boolean showPreciseMoveInto,
		boolean showMoveIntoLine,
		boolean showInsertionLine
	) {
	}
}







