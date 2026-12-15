package com.wwaypoints.importers.xaero;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.LiveBackupRestore;
import com.wwaypoints.client.WaypointFileEdit;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.screen.WaypointUndoHistoryStore;

import java.util.Set;

/** Keep background work bound to the save the player chose when pressing Import. */
record XaeroImportTarget(String worldId, WaypointStorage.WorldLocation storageLocation,
	long generation, long saveSequence, long pendingEditSequence) {
	static XaeroImportTarget capture() {
		return new XaeroImportTarget(WaypointsClient.getCurrentWorldId(), WaypointStorage.getActiveLocation(),
			LiveBackupRestore.generation(), WaypointsClient.waypointSaveSequence(), WaypointFileEdit.pendingEditSequence());
	}

	static final class Failure extends IllegalStateException {
		Failure(String message) {
			super(message);
		}
	}

	private static String label(WaypointStorage.DimensionKey dimension) {
		return switch (dimension) {
			case OVERWORLD -> "Overworld";
			case NETHER -> "Nether";
			case END -> "End";
		};
	}

	private boolean current() {
		return equals(capture());
	}

	private void requireCurrent() {
		if (!current()) throw new Failure("The destination changed during import.");
	}

	record Source(WaypointStorage.LoadResult data, WaypointFileEdit edit) {}

	Source load(WaypointStorage.DimensionKey dimension) {
		requireCurrent();
		var edit = WaypointFileEdit.begin(worldId, dimension.id, storageLocation);
		if (edit == null) throw new Failure("Could not read " + label(dimension) + " waypoints.");
		WaypointStorage.LoadResult data = WaypointStorage.loadForUpdate(worldId, dimension, storageLocation);
		if (data == null) throw new Failure("Could not read " + label(dimension) + " waypoints.");
		return new Source(data, edit);
	}

	void save(WaypointStorage.DimensionKey dimension, WaypointManager manager, Source source) {
		requireCurrent();
		var previous = source.data();
		var data = new WaypointStorage.LoadResult(manager.getInternal(), manager.getClumpsByIdInternal(),
			manager.getGroupsByIdInternal(), manager.getFoldersByIdInternal(), previous.foldedGroupIds(),
			previous.foldedFolderIds(), previous.waypointMenuNavStack());
		if (!source.edit().save(data, this::current)) {
			requireCurrent();
			throw new Failure("Could not save " + label(dimension) + " waypoints.");
		}
	}

	// Client thread. A later failure must not leave the live editor pointing at pre-import data.
	void publish(Set<WaypointStorage.DimensionKey> written) {
		if (generation != LiveBackupRestore.generation()) return;
		boolean reload = false;
		for (WaypointStorage.DimensionKey dimension : written) {
			WaypointUndoHistoryStore.invalidateDimension(worldId, storageLocation, dimension.id);
			reload |= WaypointStorage.sameDimensionFile(storageLocation, dimension.id, WaypointsClient.getActiveDimensionId());
		}
		if (reload && current()) WaypointsClient.reloadActiveDimensionWaypoints();
	}
}
