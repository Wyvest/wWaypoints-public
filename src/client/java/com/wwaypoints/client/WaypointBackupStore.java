package com.wwaypoints.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class WaypointBackupStore {
	private static final int MAX_BACKUPS_PER_DIMENSION = 3;
	private static final DateTimeFormatter BACKUP_TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

	private WaypointBackupStore() {
	}

	static Path backupDir(Path path) {
		Path parent = path != null ? path.getParent() : null;
		return (parent != null ? parent : Path.of(".")).resolve("backups");
	}

	static String backupPrefix(Path path) {
		String name = path != null && path.getFileName() != null ? path.getFileName().toString() : "unknown.json";
		if (name.endsWith(".json")) {
			name = name.substring(0, name.length() - 5);
		}
		return name + ".";
	}

	static boolean isBackupOf(Path primary, Path candidate) {
		String name = candidate.getFileName().toString();
		String prefix = backupPrefix(primary);
		return name.startsWith(prefix) && name.substring(prefix.length()).matches(
			"\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}(?:-\\d+)?\\.json");
	}

	static void writeBackup(Path path, Predicate<Path> isLoadable) throws IOException {
		Path dir = backupDir(path);
		Files.createDirectories(dir);
		if (!isLoadable.test(path)) {
			pruneBackups(path, isLoadable);
			return;
		}
		if (hasMatchingBackup(path)) {
			pruneBackups(path, isLoadable);
			return;
		}
		String stamp = LocalDateTime.now().format(BACKUP_TIMESTAMP);
		Path backup = dir.resolve(backupPrefix(path) + stamp + ".json");
		int suffix = 1;
		while (Files.exists(backup)) {
			backup = dir.resolve(backupPrefix(path) + stamp + "-" + suffix++ + ".json");
		}
		Files.copy(path, backup, StandardCopyOption.COPY_ATTRIBUTES);
		pruneBackups(path, isLoadable);
	}

	static void pruneBackups(Path path, Predicate<Path> isLoadable) {
		Path dir = backupDir(path);
		if (!Files.isDirectory(dir)) {
			return;
		}
		String prefix = backupPrefix(path);
		try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
			List<Path> backups = stream
				.filter(p -> {
					String name = p.getFileName().toString();
					return isBackupOf(path, p);
				})
				.sorted((a, b) -> {
					try {
						return Files.getLastModifiedTime(b).compareTo(Files.getLastModifiedTime(a));
					} catch (IOException ignored) {
						return b.getFileName().toString().compareTo(a.getFileName().toString());
					}
				})
				.toList();
			List<Path> uniqueBackups = new ArrayList<>();
			List<Path> invalidBackups = new ArrayList<>();
			for (Path backup : backups) {
				if (!isLoadable.test(backup)) {
					invalidBackups.add(backup);
					continue;
				}
				boolean duplicate = false;
				for (Path kept : uniqueBackups) {
					try {
						if (sameFileContent(backup, kept)) {
							duplicate = true;
							break;
						}
					} catch (IOException ignored) {
					}
				}
				if (duplicate) {
					deleteQuietly(backup);
				} else {
					uniqueBackups.add(backup);
				}
			}
			if (!uniqueBackups.isEmpty()) {
				invalidBackups.forEach(WaypointBackupStore::deleteQuietly);
			}
			for (int i = MAX_BACKUPS_PER_DIMENSION; i < uniqueBackups.size(); i++) {
				deleteQuietly(uniqueBackups.get(i));
			}
		} catch (IOException ignored) {
		}
	}

	static boolean sameFileContent(Path a, Path b) throws IOException {
		if (a == null || b == null || !Files.isRegularFile(a) || !Files.isRegularFile(b)) {
			return false;
		}
		if (Files.size(a) != Files.size(b)) {
			return false;
		}
		return Files.mismatch(a, b) == -1L;
	}

	private static boolean hasMatchingBackup(Path path) {
		Path dir = backupDir(path);
		if (!Files.isDirectory(dir)) {
			return false;
		}
		String prefix = backupPrefix(path);
		try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
			for (Path backup : stream.filter(p -> {
				String name = p.getFileName().toString();
				return isBackupOf(path, p);
			}).toList()) {
				try {
					if (sameFileContent(path, backup)) {
						return true;
					}
				} catch (IOException ignored) {
				}
			}
		} catch (IOException ignored) {
		}
		return false;
	}

	private static void deleteQuietly(Path path) {
		try {
			Files.deleteIfExists(path);
		} catch (IOException ignored) {
		}
	}
}
