package com.wwaypoints.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;

/**
 * One-time filesystem safety work for large save-format migrations.
 */
public final class WwSaveMigration {
	public static final int CURRENT_SAVE_MIGRATION_VERSION = 1;
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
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
			copyTree(oldDir, tempBackupDir);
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
			This folder is a full copy of the old wwaypoints mod data folder from before the 0.6.0 migration.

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
