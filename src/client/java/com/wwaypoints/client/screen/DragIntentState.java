package com.wwaypoints.client.screen;

final class DragIntentState {
	final DragIntent intent;
	final DropTarget target;
	final boolean moveInto;
	final String invalidReason;
	final int rowY;

	DragIntentState(DragIntent intent, DropTarget target, boolean moveInto, String invalidReason, int rowY) {
		this.intent = intent;
		this.target = target;
		this.moveInto = moveInto;
		this.invalidReason = invalidReason;
		this.rowY = rowY;
	}
}
