package com.wwaypoints.client.screen;

import java.util.Set;

final class WaypointListRowRenderState {
	private WaypointListRowRenderState() {
	}

	static State create(
		ListEntry entry,
		double baseY,
		float entryAnim,
		int listRowHeight,
		int listLeft,
		int listWidth,
		int mouseY,
		boolean mouseOverList,
		boolean blockHighlightActive,
		String selectedId,
		String passiveSelectedId,
		Set<String> multiSelectedIds,
		boolean draggingActive,
		ListEntry draggingEntry,
		boolean multiDragging,
		ListEntry dropTargetEntry,
		boolean showInvalid,
		boolean showDropInto,
		boolean marqueeRowIntersects,
		long nowMs,
		long lastDropSuccessAtMs,
		Set<String> lastDropSuccessIds,
		long lastDropRejectedAtMs,
		Set<String> lastDropRejectedIds,
		String lastDimConvertHighlightId,
		long lastDimConvertHighlightAtMs
	) {
		int animOffset = (int) Math.round((1.0f - entryAnim) * 6.0f);
		int drawY = (int) Math.round(baseY - animOffset);
		String entryId = entry != null && entry.waypoint != null ? entry.waypoint.getId() : null;
		boolean hovered = !blockHighlightActive
			&& mouseOverList
			&& mouseY >= drawY && mouseY <= drawY + listRowHeight;
		boolean selected = entryId != null && ((selectedId != null && selectedId.equals(entryId)) || (passiveSelectedId != null && passiveSelectedId.equals(entryId)));
		boolean multi = entryId != null && multiSelectedIds.contains(entryId);
		boolean dragging = draggingActive
			&& draggingEntry != null
			&& draggingEntry.waypoint != null
			&& entryId != null
			&& (multiDragging ? multiSelectedIds.contains(entryId) : draggingEntry.waypoint.getId().equals(entryId));
		boolean dropTarget = dropTargetEntry != null
			&& dropTargetEntry.waypoint != null
			&& entryId != null
			&& dropTargetEntry.waypoint.getId().equals(entryId);
		boolean invalidRow = showInvalid && !blockHighlightActive;
		boolean dropIntoRow = showDropInto && !blockHighlightActive;
		boolean dropSuccess = entryId != null && (nowMs - lastDropSuccessAtMs) < 260L && lastDropSuccessIds.contains(entryId);
		boolean dropRejected = entryId != null && (nowMs - lastDropRejectedAtMs) < 280L && lastDropRejectedIds.contains(entryId);
		int rowOffsetX = 0;
		if (dropRejected) {
			double t = (nowMs - lastDropRejectedAtMs) / 280.0;
			double amp = Math.max(0.0, 4.0 * (1.0 - t));
			rowOffsetX = (int) Math.round(Math.sin(t * Math.PI * 6.0) * amp);
		}
		boolean dimConvertHighlight = entryId != null
			&& lastDimConvertHighlightId != null
			&& lastDimConvertHighlightId.equals(entryId)
			&& (nowMs - lastDimConvertHighlightAtMs) < 2000L;
		int rowLeft = listLeft + rowOffsetX;
		return new State(
			drawY,
			hovered,
			selected,
			multi,
			dragging,
			dropTarget,
			invalidRow,
			dropIntoRow,
			marqueeRowIntersects,
			dropSuccess,
			dropRejected,
			dimConvertHighlight,
			rowLeft,
			rowLeft + listWidth
		);
	}

	record State(
		int drawY,
		boolean hovered,
		boolean selected,
		boolean multi,
		boolean dragging,
		boolean dropTarget,
		boolean invalidRow,
		boolean dropIntoRow,
		boolean inMarquee,
		boolean dropSuccess,
		boolean dropRejected,
		boolean dimConvertHighlight,
		int rowLeft,
		int rowRight
	) {
	}
}







