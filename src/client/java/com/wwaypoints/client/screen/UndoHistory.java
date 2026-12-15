package com.wwaypoints.client.screen;

import java.util.ArrayDeque;

final class UndoHistory {
	final Object identity = new Object();
	final ArrayDeque<UndoState> undoStack = new ArrayDeque<>();
	final ArrayDeque<UndoState> redoStack = new ArrayDeque<>();
}
