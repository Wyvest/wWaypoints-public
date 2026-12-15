package com.wwaypoints.client;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** A detached merge may only replace the dimension it actually read. */
public final class WaypointFileEdit {
	public enum CopyMode { MERGE, REPLACE }

	// Only the client thread increments this. A worker can finish before a delayed save is queued.
	private static volatile long pendingEditSequence;
	private final Path path;
	private final WaypointStorage.WorldLocation destination;
	private final String contentId;

	private WaypointFileEdit(Path path, WaypointStorage.WorldLocation destination, String contentId) {
		this.path = path;
		this.destination = destination;
		this.contentId = contentId;
	}

	public static void notePendingEdit() {
		pendingEditSequence++;
	}

	public static long pendingEditSequence() {
		return pendingEditSequence;
	}

	public static WaypointFileEdit begin(String world, String dimensionId, WaypointStorage.WorldLocation destination) {
		if (!Objects.equals(destination, WaypointStorage.getActiveLocation())) return null;
		WaypointStorage.flushPendingSaves();
		// In a legacy world the migration can create the primary that loadForUpdate will read.
		if (destination == null) WaypointStoragePaths.prepareLegacyFiles(world);
		Path path = WaypointStoragePaths.getPathForDimensionId(world, dimensionId, destination);
		try {
			return new WaypointFileEdit(path, destination, WaypointSaveValidation.contentId(path));
		} catch (IOException error) {
			return null;
		}
	}

	public boolean save(WaypointStorage.LoadResult data, BooleanSupplier current) {
		if (!current.getAsBoolean()) return false;
		JsonObject root = WaypointStorageSerializer.buildRoot(data.waypoints(), data.clumpsById(), data.groupsById(),
			data.foldersById(), data.foldedGroupIds(), data.foldedFolderIds(), data.waypointMenuNavStack());
		return replace(root, current, null);
	}

	public boolean saveCopy(JsonObject projection) {
		return saveCopy(projection, CopyMode.MERGE);
	}

	public boolean saveCopy(JsonObject projection, CopyMode mode) {
		return replace(WorldCopyDimensionCodec.encode(projection), () -> true, Objects.requireNonNull(mode));
	}

	private boolean replace(JsonObject root, BooleanSupplier current, CopyMode copyMode) {
		// Flush outside the writer lock. The queue drains through this same writer.
		WaypointStorage.flushPendingSaves();
		BooleanSupplier valid = () -> Objects.equals(destination, WaypointStorage.getActiveLocation()) && current.getAsBoolean();
		synchronized (WaypointStorageWriter.class) {
			try {
				if (!valid.getAsBoolean() || !contentId.equals(WaypointSaveValidation.contentId(path))) return false;
				Path preserved = null;
				if (copyMode != null && !contentId.isEmpty()) {
					Path backup = path.resolveSibling(path.getFileName() + ".bak");
					// An explicit replacement must not copy a broken primary over the last readable backup.
					if (!Files.exists(backup) || WaypointSaveValidation.isLoadable(path) || !WaypointSaveValidation.isLoadable(backup)) {
						Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
						if (copyMode == CopyMode.REPLACE) preserved = backup;
					}
				}
				return WaypointStorageWriter.write(path, root, valid, preserved);
			} catch (IOException error) {
				return false;
			}
		}
	}
}
