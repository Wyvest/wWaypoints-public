package com.wwaypoints.client.screen;

final class ResolvedDropTarget {
	final DropMode mode;
	final DropTarget target;
	final int rowY;
	final ListEntry containerEntry;
	final String invalidReason;
	final boolean greenActive;

	ResolvedDropTarget(DropMode mode, DropTarget target, int rowY, ListEntry containerEntry, String invalidReason, boolean greenActive) {
		this.mode = mode;
		this.target = target;
		this.rowY = rowY;
		this.containerEntry = containerEntry;
		this.invalidReason = invalidReason;
		this.greenActive = greenActive;
	}
}
