package com.wwaypoints.client.screen;

import java.util.ArrayDeque;
import java.util.Objects;

final class WaypointUndoStackModel {
	private WaypointUndoStackModel() {
	}

	static void push(ArrayDeque<UndoState> undoStack, ArrayDeque<UndoState> redoStack, UndoState state, int limit) {
		if (state == null || undoStack == null || redoStack == null) {
			return;
		}
		undoStack.push(state);
		while (undoStack.size() > limit) {
			undoStack.removeLast();
		}
		redoStack.clear();
	}

	static EditCaptureState updateEditCapture(String currentKey, boolean captured, String nextKey) {
		String key = nextKey != null ? nextKey : "";
		if (!Objects.equals(currentKey, key)) {
			return new EditCaptureState(key, false);
		}
		return new EditCaptureState(currentKey, captured);
	}

	static UndoState undoTarget(ArrayDeque<UndoState> undoStack, ArrayDeque<UndoState> redoStack, UndoState current) {
		if (undoStack.isEmpty()) {
			return null;
		}
		redoStack.push(current);
		return undoStack.pop();
	}

	static UndoState redoTarget(ArrayDeque<UndoState> undoStack, ArrayDeque<UndoState> redoStack, UndoState current, int limit) {
		if (redoStack.isEmpty()) {
			return null;
		}
		undoStack.push(current);
		while (undoStack.size() > limit) {
			undoStack.removeLast();
		}
		return redoStack.pop();
	}

	record EditCaptureState(String key, boolean captured) {
	}
}







