package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Locale;

/**
 * One-time filesystem safety work for large save-format migrations.
 */
public final class WwSaveMigration {
	public static final int CURRENT_SAVE_MIGRATION_VERSION = 1;
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
	private static final Gson GSON = new GsonBuilder().create();
	private static final String OLD_BACKUP_FOLDER = "wwaypoints_old";
	private static volatile boolean backupChecked;

	private WwSaveMigration() {
	}

	public static Path oldBackupDir() {
		Path base = WwPaths.baseDir();
		Path parent = base.toAbsolutePath().normalize().getParent();
		return (parent != null ? parent : WwPaths.gameDir()).resolve(OLD_BACKUP_FOLDER);
	}

	public static synchronized void ensureOldDataBackupIfNeeded() {
		if (backupChecked) {
			return;
		}
		backupChecked = true;

		Path oldDir = WwPaths.baseDir();
		if (!Files.exists(oldDir)) {
			return;
		}

		Path backupDir = oldBackupDir();
		if (Files.exists(backupDir)) {
			ensureReadme(backupDir);
			return;
		}

		Path tempBackupDir = backupDir.resolveSibling(backupDir.getFileName().toString() + ".tmp");
		try {
			deleteTempBackupIfSafe(tempBackupDir, backupDir);
			Files.createDirectories(tempBackupDir);
			boolean copiedLegacyFiles = copyLegacyFiles(oldDir, tempBackupDir);
			if (!copiedLegacyFiles) {
				deleteTempBackupIfSafe(tempBackupDir, backupDir);
				LOGGER.info("Skipped wWaypoints pre-0.6.0 backup because no legacy files were found in {}", oldDir);
				return;
			}
			ensureReadme(tempBackupDir);
			try {
				Files.move(tempBackupDir, backupDir, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tempBackupDir, backupDir);
			}
			LOGGER.info("Created wWaypoints pre-0.6.0 backup at {}", backupDir);
		} catch (Exception e) {
			try {
				deleteTempBackupIfSafe(tempBackupDir, backupDir);
			} catch (Exception ignored) {
			}
			LOGGER.warn("Failed to create wWaypoints pre-0.6.0 backup at {}", backupDir, e);
		}
	}

	public static synchronized void resetForTests() {
		backupChecked = false;
	}

	private static boolean copyLegacyFiles(Path sourceRoot, Path targetRoot) throws IOException {
		boolean copied = false;

		Path legacyWorlds = findDirectChild(sourceRoot, "worlds");
		if (legacyWorlds != null && Files.exists(legacyWorlds)) {
			copied |= copyLegacyWaypointTree(legacyWorlds, targetRoot.resolve("worlds"));
		}

		Path config = sourceRoot.resolve("config").resolve("wwaypoints.json");
		boolean legacyConfig = isLegacyConfig(config);
		if (legacyConfig) {
			copyFile(config, targetRoot.resolve("config").resolve("wwaypoints.json"));
			copied = true;
		}
		Path configBackup = sourceRoot.resolve("config").resolve("wwaypoints.json.bak");
		if (isLegacyConfig(configBackup) || legacyConfig && Files.exists(configBackup)) {
			copyFile(configBackup, targetRoot.resolve("config").resolve("wwaypoints.json.bak"));
			copied = true;
		}

		try (java.util.stream.Stream<Path> stream = Files.list(sourceRoot)) {
			for (Path child : stream.toList()) {
				String name = child.getFileName().toString();
				if (isReservedTopLevelPath(name)) {
					continue;
				}
				if (Files.isRegularFile(child) && name.toLowerCase(Locale.ROOT).endsWith(".json") && isLegacyWaypointSave(child)) {
					copyFile(child, targetRoot.resolve(name));
					copied = true;
				} else if (Files.isDirectory(child) && containsLegacyWaypointSave(child)) {
					copyTree(child, targetRoot.resolve(name));
					copied = true;
				}
			}
		}

		return copied;
	}

	private static boolean isReservedTopLevelPath(String name) {
		String normalized = name.toLowerCase(Locale.ROOT);
		return "config".equals(normalized) || "worlds".equals(normalized) || OLD_BACKUP_FOLDER.equals(normalized);
	}

	private static Path findDirectChild(Path dir, String exactName) throws IOException {
		try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
			for (Path child : stream.toList()) {
				if (child.getFileName().toString().equals(exactName)) {
					return child;
				}
			}
		}
		return null;
	}

	private static boolean copyLegacyWaypointTree(Path sourceRoot, Path targetRoot) throws IOException {
		boolean copied = false;
		try (java.util.stream.Stream<Path> stream = Files.list(sourceRoot)) {
			for (Path child : stream.toList()) {
				String name = child.getFileName().toString();
				if (Files.isRegularFile(child) && name.toLowerCase(Locale.ROOT).endsWith(".json") && isLegacyWaypointSave(child)) {
					copyFile(child, targetRoot.resolve(name));
					copied = true;
				} else if (Files.isDirectory(child) && containsLegacyWaypointSave(child)) {
					copyTree(child, targetRoot.resolve(name));
					copied = true;
				}
			}
		}
		return copied;
	}

	private static boolean containsLegacyWaypointSave(Path dir) throws IOException {
		try (java.util.stream.Stream<Path> stream = Files.walk(dir)) {
			for (Path path : stream.toList()) {
				if (Files.isRegularFile(path) && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json") && isLegacyWaypointSave(path)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isLegacyWaypointSave(Path path) {
		if (!Files.isRegularFile(path)) {
			return false;
		}
		try (Reader reader = Files.newBufferedReader(path)) {
			JsonElement root = GSON.fromJson(reader, JsonElement.class);
			if (root == null || root.isJsonNull()) {
				return false;
			}
			if (root.isJsonArray()) {
				return true;
			}
			if (!root.isJsonObject()) {
				return false;
			}
			JsonObject obj = root.getAsJsonObject();
			if (isCurrentDimensionSave(obj)) {
				return false;
			}
			return obj.has("version") || obj.has("waypoints");
		} catch (Exception e) {
			return true;
		}
	}

	private static boolean isCurrentDimensionSave(JsonObject obj) {
		if (getInt(obj, "format", -1) >= 10) {
			return true;
		}
		JsonElement schema = obj.get("schema");
		return schema != null && schema.isJsonPrimitive() && schema.getAsString().startsWith("wwaypoints.");
	}

	private static boolean isLegacyConfig(Path path) {
		if (!Files.isRegularFile(path)) {
			return false;
		}
		try (Reader reader = Files.newBufferedReader(path)) {
			JsonElement root = GSON.fromJson(reader, JsonElement.class);
			if (root == null || !root.isJsonObject()) {
				return true;
			}
			JsonObject obj = root.getAsJsonObject();
			return getInt(obj, "saveMigrationVersion", 0) < CURRENT_SAVE_MIGRATION_VERSION;
		} catch (Exception e) {
			return true;
		}
	}

	private static int getInt(JsonObject obj, String name, int fallback) {
		JsonElement el = obj.get(name);
		if (el == null || !el.isJsonPrimitive()) {
			return fallback;
		}
		try {
			return el.getAsInt();
		} catch (Exception e) {
			return fallback;
		}
	}

	private static void copyTree(Path sourceRoot, Path targetRoot) throws IOException {
		try (java.util.stream.Stream<Path> stream = Files.walk(sourceRoot)) {
			for (Path source : stream.toList()) {
				Path relative = sourceRoot.relativize(source);
				Path target = targetRoot.resolve(relative);
				if (Files.isDirectory(source)) {
					Files.createDirectories(target);
					continue;
				}
				Path parent = target.getParent();
				if (parent != null) {
					Files.createDirectories(parent);
				}
				Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
			}
		}
	}

	private static void copyFile(Path source, Path target) throws IOException {
		Path parent = target.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
	}

	private static void deleteTempBackupIfSafe(Path tempBackupDir, Path finalBackupDir) throws IOException {
		if (tempBackupDir == null || finalBackupDir == null || !Files.exists(tempBackupDir)) {
			return;
		}
		Path temp = tempBackupDir.toAbsolutePath().normalize();
		Path expectedParent = finalBackupDir.toAbsolutePath().normalize().getParent();
		if (expectedParent == null || !expectedParent.equals(temp.getParent()) || !temp.getFileName().toString().endsWith(".tmp")) {
			throw new IOException("Refusing to delete unexpected migration temp path: " + temp);
		}
		try (java.util.stream.Stream<Path> stream = Files.walk(temp)) {
			for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) {
				Files.deleteIfExists(path);
			}
		}
	}

	private static void ensureReadme(Path backupDir) {
		Path readme = backupDir.resolve("readme.txt");
		if (Files.exists(readme)) {
			return;
		}
		String text = """
			This folder contains legacy pre-0.6.0 wWaypoints files copied before the 0.6.0 migration.

			To downgrade back to the previous version:

			1. Close Minecraft.
			2. Delete the current .minecraft/wwaypoints folder.
			3. Rename .minecraft/wwaypoints_old to .minecraft/wwaypoints.
			4. Launch the older version of the mod.
			""";
		try {
			Files.createDirectories(backupDir);
			Files.writeString(readme, text);
		} catch (IOException e) {
			LOGGER.warn("Failed to write wWaypoints migration backup readme at {}", readme, e);
		}
	}
}
