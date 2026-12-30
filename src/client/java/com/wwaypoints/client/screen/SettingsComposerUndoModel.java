package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.UnaryOperator;

final class SettingsComposerUndoModel {
	/** Everything one Stylist edit can change: the layers plus the label height and fade range beside them. */
	record State(LabelComposition composition, float labelHeight, Float fadeStart, Float fadeEnd) {
		static State of(ModConfig cfg, LabelComposition composition) {
			return cfg == null || composition == null ? null
				: new State(composition, cfg.labelEyeOffset, cfg.labelFadeStartBlocks, cfg.labelFadeEndBlocks);
		}

		void applyTo(ModConfig cfg) {
			cfg.defaultLabelComposition = composition;
			cfg.labelEyeOffset = labelHeight;
			cfg.labelFadeStartBlocks = fadeStart;
			cfg.labelFadeEndBlocks = fadeEnd;
		}

		private State copy() {
			return new State(LabelCompositions.deepCopy(composition), labelHeight, fadeStart, fadeEnd);
		}
	}

	private final Gson gson = new Gson();
	private final int limit;
	private final Deque<State> undoStack = new ArrayDeque<>();
	private final Deque<State> redoStack = new ArrayDeque<>();
	private State baseline;
	private String baselineKey = "";
	private boolean transactionActive;
	private State transactionBefore;
	private String transactionBeforeKey = "";
	private String target = "";

	SettingsComposerUndoModel(int limit) {
		this.limit = Math.max(1, limit);
	}

	/** Brings a change made elsewhere into every step, so going back undoes only this player's edits. */
	void rebase(UnaryOperator<State> change) {
		rebase(undoStack, change);
		rebase(redoStack, change);
		if (baseline != null) {
			baseline = change.apply(baseline);
			baselineKey = snapshotKey(baseline);
		}
		if (transactionBefore != null) {
			transactionBefore = change.apply(transactionBefore);
			transactionBeforeKey = snapshotKey(transactionBefore);
		}
	}

	private static void rebase(Deque<State> steps, UnaryOperator<State> change) {
		List<State> changed = steps.stream().map(change).toList();
		steps.clear();
		steps.addAll(changed);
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

	void beginTransaction(State state) {
		if (state == null || transactionActive) {
			return;
		}
		ensureBaseline(state);
		transactionActive = true;
		transactionBefore = state.copy();
		transactionBeforeKey = snapshotKey(state);
	}

	void endTransaction(State state) {
		if (!transactionActive) {
			return;
		}
		State before = transactionBefore;
		String beforeKey = transactionBeforeKey;
		cancelTransaction();
		if (state == null || before == null || beforeKey == null || beforeKey.isEmpty()) {
			return;
		}
		String currentKey = snapshotKey(state);
		if (currentKey.equals(beforeKey)) {
			baseline = state.copy();
			baselineKey = currentKey;
			return;
		}
		pushUndo(before);
		redoStack.clear();
		baseline = state.copy();
		baselineKey = currentKey;
	}

	void cancelTransaction() {
		transactionActive = false;
		transactionBefore = null;
		transactionBeforeKey = "";
	}

	void ensureBaseline(State state) {
		if (state == null) {
			baseline = null;
			baselineKey = "";
			return;
		}
		String key = snapshotKey(state);
		if (baseline == null || baselineKey == null || baselineKey.isEmpty()) {
			baseline = state.copy();
			baselineKey = key;
		}
	}

	void recordIfChanged(State state) {
		if (state == null || transactionActive) {
			return;
		}
		ensureBaseline(state);
		String currentKey = snapshotKey(state);
		if (currentKey.equals(baselineKey)) {
			return;
		}
		pushUndo(baseline);
		redoStack.clear();
		baseline = state.copy();
		baselineKey = currentKey;
	}

	State undo(State currentState) {
		if (currentState == null) {
			return null;
		}
		cancelTransaction();
		ensureBaseline(currentState);
		if (undoStack.isEmpty()) {
			return null;
		}
		State current = currentState.copy();
		State previous = undoStack.pop();
		redoStack.push(current);
		State next = previous.copy();
		baseline = next.copy();
		baselineKey = snapshotKey(next);
		return next;
	}

	State redo(State currentState) {
		if (currentState == null) {
			return null;
		}
		cancelTransaction();
		ensureBaseline(currentState);
		if (redoStack.isEmpty()) {
			return null;
		}
		State current = currentState.copy();
		State next = redoStack.pop();
		pushUndo(current);
		State applied = next.copy();
		baseline = applied.copy();
		baselineKey = snapshotKey(applied);
		return applied;
	}

	String snapshotKey(State state) {
		return state == null ? "" : state.labelHeight + "|" + state.fadeStart + "|" + state.fadeEnd + "|" + gson.toJson(state.composition);
	}

	private void pushUndo(State state) {
		if (state == null) {
			return;
		}
		undoStack.push(state.copy());
		while (undoStack.size() > limit) {
			undoStack.removeLast();
		}
	}
}







