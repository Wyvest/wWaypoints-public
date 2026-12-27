package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;

import java.util.ArrayDeque;
import java.util.Deque;

final class SettingsComposerUndoModel {
	private final Gson gson = new Gson();
	private final int limit;
	private final Deque<LabelComposition> undoStack = new ArrayDeque<>();
	private final Deque<LabelComposition> redoStack = new ArrayDeque<>();
	private LabelComposition baseline;
	private String baselineKey = "";
	private boolean transactionActive;
	private LabelComposition transactionBefore;
	private String transactionBeforeKey = "";
	private String target = "";

	SettingsComposerUndoModel(int limit) {
		this.limit = Math.max(1, limit);
	}

	/** History belongs to one edited style. Editing another one starts over instead of inheriting its snapshots. */
	SettingsComposerUndoModel forTarget(String nextTarget) {
		String next = nextTarget != null ? nextTarget : "";
		if (!next.equals(target)) {
			reset();
			target = next;
		}
		return this;
	}

	void reset() {
		undoStack.clear();
		redoStack.clear();
		baseline = null;
		baselineKey = "";
		cancelTransaction();
	}

	void beginTransaction(LabelComposition comp) {
		if (comp == null || transactionActive) {
			return;
		}
		ensureBaseline(comp);
		transactionActive = true;
		transactionBefore = LabelCompositions.deepCopy(comp);
		transactionBeforeKey = snapshotKey(comp);
	}

	void endTransaction(LabelComposition comp) {
		if (!transactionActive) {
			return;
		}
		LabelComposition before = transactionBefore;
		String beforeKey = transactionBeforeKey;
		cancelTransaction();
		if (comp == null || before == null || beforeKey == null || beforeKey.isEmpty()) {
			return;
		}
		String currentKey = snapshotKey(comp);
		if (currentKey.equals(beforeKey)) {
			baseline = LabelCompositions.deepCopy(comp);
			baselineKey = currentKey;
			return;
		}
		pushUndo(before);
		redoStack.clear();
		baseline = LabelCompositions.deepCopy(comp);
		baselineKey = currentKey;
	}

	void cancelTransaction() {
		transactionActive = false;
		transactionBefore = null;
		transactionBeforeKey = "";
	}

	void ensureBaseline(LabelComposition comp) {
		if (comp == null) {
			baseline = null;
			baselineKey = "";
			return;
		}
		String key = snapshotKey(comp);
		if (baseline == null || baselineKey == null || baselineKey.isEmpty()) {
			baseline = LabelCompositions.deepCopy(comp);
			baselineKey = key;
		}
	}

	void recordIfChanged(LabelComposition comp) {
		if (comp == null || transactionActive) {
			return;
		}
		ensureBaseline(comp);
		String currentKey = snapshotKey(comp);
		if (currentKey.equals(baselineKey)) {
			return;
		}
		pushUndo(baseline);
		redoStack.clear();
		baseline = LabelCompositions.deepCopy(comp);
		baselineKey = currentKey;
	}

	LabelComposition undo(LabelComposition currentComposition) {
		if (currentComposition == null) {
			return null;
		}
		cancelTransaction();
		ensureBaseline(currentComposition);
		if (undoStack.isEmpty()) {
			return null;
		}
		LabelComposition current = LabelCompositions.deepCopy(currentComposition);
		LabelComposition previous = undoStack.pop();
		redoStack.push(current);
		LabelComposition next = LabelCompositions.deepCopy(previous);
		baseline = LabelCompositions.deepCopy(next);
		baselineKey = snapshotKey(next);
		return next;
	}

	LabelComposition redo(LabelComposition currentComposition) {
		if (currentComposition == null) {
			return null;
		}
		cancelTransaction();
		ensureBaseline(currentComposition);
		if (redoStack.isEmpty()) {
			return null;
		}
		LabelComposition current = LabelCompositions.deepCopy(currentComposition);
		LabelComposition next = redoStack.pop();
		pushUndo(current);
		LabelComposition applied = LabelCompositions.deepCopy(next);
		baseline = LabelCompositions.deepCopy(applied);
		baselineKey = snapshotKey(applied);
		return applied;
	}

	String snapshotKey(LabelComposition comp) {
		return comp == null ? "" : gson.toJson(comp);
	}

	private void pushUndo(LabelComposition comp) {
		if (comp == null) {
			return;
		}
		undoStack.push(LabelCompositions.deepCopy(comp));
		while (undoStack.size() > limit) {
			undoStack.removeLast();
		}
	}
}







