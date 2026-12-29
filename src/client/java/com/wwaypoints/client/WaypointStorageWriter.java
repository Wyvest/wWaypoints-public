package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsMod;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.BooleanSupplier;

/** Performs validated atomic waypoint writes and backup rotation. */
final class WaypointStorageWriter {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private WaypointStorageWriter() {
	}

	static boolean write(Path path, JsonObject root) {
		return write(path, root, () -> true);
	}

	// An import thread and the normal save queue share the same staging file.
	// Check again after I/O so an older import cannot replace a newer client edit.
	static boolean write(Path path, JsonObject root, BooleanSupplier current) {
		return write(path, root, current, null);
	}

	static synchronized boolean write(Path path, JsonObject root, BooleanSupplier current, Path replacementBackup) {
		if (!replace(path, root, current, replacementBackup)) return false;
		WaypointSaveQueue.written(path);
		return true;
	}

	private static boolean replace(Path path, JsonObject root, BooleanSupplier current, Path replacementBackup) {
		if (!current.getAsBoolean()) return false;
		SaveMigration.ensureOldDataBackupIfNeeded();
		Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
		try {
			Files.createDirectories(path.getParent());
			try (BufferedWriter writer = Files.newBufferedWriter(tmp)) {
				GSON.toJson(root, writer);
			}
		} catch (IOException | com.google.gson.JsonIOException error) {
			WaypointsMod.LOGGER.error("Cannot stage waypoint dimension {}", path.getFileName(), error);
			return false;
		}
		if (!WaypointSaveValidation.validateStaged(tmp)) {
			WaypointsMod.LOGGER.error("Rejected unreadable waypoint dimension {}", path.getFileName());
			return discard(tmp);
		}
		if (!current.getAsBoolean()) return discard(tmp);
		try {
			if (Files.exists(path) && WaypointBackupStore.sameFileContent(path, tmp)) {
				Files.deleteIfExists(tmp);
				WaypointBackupStore.pruneBackups(path, WaypointSaveValidation::isLoadable);
				return current.getAsBoolean();
			}
		} catch (IOException ignored) {
		}
		if (!Files.notExists(path)) {
			// An ordinary load falls back to an empty list when every copy is unreadable.
			// A later autosave must not turn that fallback into a deliberate deletion.
			boolean readable = WaypointSaveValidation.isLoadable(path);
			if (!readable && WaypointStorage.readableBackup(path) == null && !preservedForReplacement(path, replacementBackup)) {
				WaypointsMod.LOGGER.error("Cannot replace unreadable waypoint dimension {} without a readable backup", path.getFileName());
				return discard(tmp);
			}
			try {
				// Keep the last pre-v11 dimension outside the rotating backup retention policy.
				Path preV11 = path.resolveSibling(path.getFileName() + ".pre-v11.bak");
				if (root.has("v11Clumps") && !Files.exists(preV11) && (!readable || needsOriginalCopy(path))) {
					Files.copy(path, preV11);
				}
			} catch (IOException | RuntimeException error) {
				WaypointsMod.LOGGER.error("Cannot preserve pre-v11 waypoint backup", error);
				return discard(tmp);
			}
			try {
				if (readable) WaypointBackupStore.backupReadablePrimary(path);
			} catch (IOException error) {
				WaypointsMod.LOGGER.warn("Cannot rotate backup for {}", path.getFileName(), error);
			}
		}
		if (!current.getAsBoolean()) return discard(tmp);
		try {
			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException ignored) {
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException error) {
				WaypointsMod.LOGGER.error("Cannot replace waypoint dimension {}", path.getFileName(), error);
				return false;
			}
		}
		WaypointBackupStore.pruneBackups(path, WaypointSaveValidation::isLoadable);
		return true;
	}

	// Only an explicit world replacement can start over from a damaged save.
	private static boolean preservedForReplacement(Path path, Path backup) {
		try {
			return backup != null && !Files.isSameFile(path, backup) && WaypointBackupStore.sameFileContent(path, backup);
		} catch (IOException error) {
			return false;
		}
	}

	private static boolean needsOriginalCopy(Path path) throws IOException {
		try (var reader = Files.newBufferedReader(path)) {
			JsonElement previous = GSON.fromJson(reader, JsonElement.class);
			return previous != null && (!previous.isJsonObject() || !previous.getAsJsonObject().has("v11Clumps"));
		}
	}

	private static boolean discard(Path tmp) {
		try {
			Files.deleteIfExists(tmp);
		} catch (IOException ignored) {
		}
		return false;
	}
}
