package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Performs validated atomic waypoint writes and backup rotation. */
final class WaypointStorageWriter {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private WaypointStorageWriter() {
	}

	static void write(Path path, JsonObject root) {
		SaveMigration.ensureOldDataBackupIfNeeded();
		try {
			Files.createDirectories(path.getParent());
		} catch (IOException ignored) {}
		Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
		try (BufferedWriter writer = Files.newBufferedWriter(tmp)) {
			GSON.toJson(root, writer);
		} catch (IOException ignored) {
			return;
		}
		if (WaypointStorage.tryLoad(tmp) == null) {
			try {
				Files.deleteIfExists(tmp);
			} catch (IOException ignored) {
			}
			return;
		}
		try {
			if (Files.exists(path) && WaypointBackupStore.sameFileContent(path, tmp)) {
				Files.deleteIfExists(tmp);
				WaypointBackupStore.pruneBackups(path, WaypointStorageWriter::isLoadable);
				return;
			}
		} catch (IOException ignored) {
		}
		if (Files.exists(path) && root.has("v11Clumps")) {
			try {
				// Keep the last pre-v11 dimension outside the rotating backup retention policy.
				Path preV11 = path.resolveSibling(path.getFileName() + ".pre-v11.bak");
				if (!Files.exists(preV11)) {
					try (var reader = Files.newBufferedReader(path)) {
						com.google.gson.JsonElement previous = GSON.fromJson(reader, com.google.gson.JsonElement.class);
						if (previous != null && (!previous.isJsonObject() || !previous.getAsJsonObject().has("v11Clumps"))) Files.copy(path, preV11);
					}
				}
			} catch (IOException | RuntimeException error) {
				com.wwaypoints.WaypointsMod.LOGGER.error("Cannot preserve pre-v11 waypoint backup", error);
				return;
			}
		}
		try {
			if (Files.exists(path)) {
				WaypointBackupStore.writeBackup(path, WaypointStorageWriter::isLoadable);
			}
		} catch (IOException ignored) {
		}
		try {
			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException ignored) {
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored2) {
			}
		}
		WaypointBackupStore.pruneBackups(path, WaypointStorageWriter::isLoadable);
	}

	private static boolean isLoadable(Path path) {
		return WaypointStorage.tryLoad(path) != null;
	}
}
