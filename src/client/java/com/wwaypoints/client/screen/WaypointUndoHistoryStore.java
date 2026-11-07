package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

final class WaypointUndoHistoryStore {
	private static long restoreGeneration = com.wwaypoints.client.LiveBackupRestore.generation();
	private static final Map<String, UndoHistory> HISTORY_BY_CONTEXT = new HashMap<>();

	private WaypointUndoHistoryStore() {
	}

	static UndoHistory loadCurrent() {
		return HISTORY_BY_CONTEXT.get(contextKey());
	}

	static boolean loadCurrentIfNeeded(boolean loaded, ArrayDeque<UndoState> undoStack, ArrayDeque<UndoState> redoStack) {
		if (loaded) {
			return true;
		}
		UndoHistory history = loadCurrent();
		if (history == null) {
			return true;
		}
		undoStack.clear();
		redoStack.clear();
		if (history.undoStack != null) {
			undoStack.addAll(history.undoStack);
		}
		if (history.redoStack != null) {
			redoStack.addAll(history.redoStack);
		}
		return true;
	}

	static void persistCurrent(ArrayDeque<UndoState> undoStack, ArrayDeque<UndoState> redoStack) {
		if ((undoStack == null || undoStack.isEmpty()) && (redoStack == null || redoStack.isEmpty())) {
			HISTORY_BY_CONTEXT.remove(contextKey());
			return;
		}
		HISTORY_BY_CONTEXT.put(
			contextKey(),
			new UndoHistory(
				new ArrayDeque<>(undoStack != null ? undoStack : new ArrayDeque<>()),
				new ArrayDeque<>(redoStack != null ? redoStack : new ArrayDeque<>())
			)
		);
	}

	private static String contextKey() {
		if (restoreGeneration != com.wwaypoints.client.LiveBackupRestore.generation()) {
			HISTORY_BY_CONTEXT.clear();
			restoreGeneration = com.wwaypoints.client.LiveBackupRestore.generation();
		}
		String worldId = WaypointsClient.getCurrentWorldId();
		String dimId = WaypointsClient.getActiveDimensionId();
		String world = (worldId == null || worldId.isBlank()) ? "unknown" : worldId;
		String dimension = (dimId == null || dimId.isBlank()) ? "minecraft:overworld" : dimId;
		return world + "|" + dimension;
	}
}







