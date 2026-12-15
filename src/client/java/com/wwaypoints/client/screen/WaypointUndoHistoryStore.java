package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.LiveBackupRestore;
import com.wwaypoints.client.WaypointStorage;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Whole-manager snapshots must stay with their original save, even when a popup closes in another dimension. */
public final class WaypointUndoHistoryStore {
	private static final Map<Context, UndoHistory> HISTORIES = new HashMap<>();
	private static long restoreGeneration = LiveBackupRestore.generation();

	private WaypointUndoHistoryStore() {
	}

	record Context(String worldId, WaypointStorage.WorldLocation location, String dimensionId, long generation) {
		boolean isCurrent() {
			return generation == LiveBackupRestore.generation()
				&& Objects.equals(worldId, WaypointsClient.getCurrentWorldId())
				&& Objects.equals(location, WaypointStorage.getActiveLocation())
				&& Objects.equals(dimensionId, WaypointsClient.getActiveDimensionId());
		}
	}

	static Context currentContext() {
		return contextFor(WaypointsClient.getActiveDimensionId());
	}

	/** Capture the owner of a confirmation or a key press before it spans another tick. */
	public static BooleanSupplier currentSaveGuard() {
		return currentContext()::isCurrent;
	}

	private static Context contextFor(String dimensionId) {
		long generation = LiveBackupRestore.generation();
		if (restoreGeneration != generation) {
			HISTORIES.clear();
			restoreGeneration = generation;
		}
		return new Context(WaypointsClient.getCurrentWorldId(), WaypointStorage.getActiveLocation(), dimensionId, generation);
	}

	static UndoHistory current() {
		return HISTORIES.computeIfAbsent(currentContext(), ignored -> new UndoHistory());
	}

	/** Client thread only. Retire unsafe full snapshots when an edit bypasses the menu and map. */
	public static void invalidateDimension(String dimensionId) {
		invalidateDimension(WaypointsClient.getCurrentWorldId(), WaypointStorage.getActiveLocation(), dimensionId);
	}

	/** An asynchronous import may finish after the player has left the destination. */
	public static void invalidateDimension(String worldId, WaypointStorage.WorldLocation location, String dimensionId) {
		HISTORIES.keySet().removeIf(context -> Objects.equals(context.worldId, worldId)
			&& Objects.equals(context.location, location)
			&& WaypointStorage.sameDimensionFile(location, dimensionId, context.dimensionId));
	}
}
