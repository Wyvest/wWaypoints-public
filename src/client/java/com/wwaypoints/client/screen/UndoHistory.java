package com.wwaypoints.client.screen;

import java.util.ArrayDeque;

final class UndoHistory {
	final ArrayDeque<UndoState> undoStack;
	final ArrayDeque<UndoState> redoStack;

	UndoHistory(ArrayDeque<UndoState> undoStack, ArrayDeque<UndoState> redoStack) {
		this.undoStack = undoStack;
		this.redoStack = redoStack;
	}
}
