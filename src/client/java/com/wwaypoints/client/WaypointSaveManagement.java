package com.wwaypoints.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Deletes only recognized waypoint data, retaining a recoverable copy outside the save catalog. */
public final class WaypointSaveManagement {
	private WaypointSaveManagement() { }

	/** Archived saves are recovery copies and must stay exactly as they were deleted. */
	public static boolean isArchived(Path path) {
		return path.toAbsolutePath().normalize().startsWith(archiveDir());
	}

	private static Path archiveDir() {
		return ModPaths.baseDir().toAbsolutePath().normalize().resolve("Deleted Saves");
	}

	public static void rename(WaypointSaveCatalog.Save save, String label) throws IOException {
		validate(save);
		WaypointSaveLabels.rename(save.directory(), label);
	}

	public static Path archive(WaypointSaveCatalog.Save save, Path activeDirectory) throws IOException {
		validate(save);
		Path source = save.directory().toAbsolutePath().normalize();
		if (activeDirectory != null && source.equals(activeDirectory.toAbsolutePath().normalize())) {
			throw new IOException("Leave this world before deleting its waypoint save.");
		}
		Path destination = archiveDir()
			.resolve(save.kind().folderName()).resolve(UUID.randomUUID().toString());
		for (Path parent = destination; parent != null; parent = parent.getParent()) {
			if (Files.isSymbolicLink(parent)) throw new IOException("Invalid deleted-save location.");
		}
		Map<Path, Path> moves = new LinkedHashMap<>();
		if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
			moves.put(source, destination.resolve(source.getFileName()));
		} else {
			for (String suffix : List.of("", ".bak", ".pre-v11.bak")) {
				Path file = source.resolveSibling(source.getFileName() + suffix);
				if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) moves.put(file, destination.resolve(file.getFileName()));
			}
			Path backups = source.getParent().resolve("backups");
			if (Files.isDirectory(backups, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(backups)) {
				try (var files = Files.list(backups)) {
					files.filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
						.filter(file -> WaypointBackupStore.isBackupOf(source, file))
						.forEach(file -> moves.put(file, destination.resolve("backups").resolve(file.getFileName())));
				}
			}
		}
		if (moves.isEmpty()) throw new IOException("This save is no longer available.");
		List<Map.Entry<Path, Path>> completed = new ArrayList<>();
		try {
			for (var move : moves.entrySet()) {
				Files.createDirectories(move.getValue().getParent());
				Files.move(move.getKey(), move.getValue());
				completed.add(move);
			}
		} catch (IOException failure) {
			for (int i = completed.size() - 1; i >= 0; i--) {
				var move = completed.get(i);
				try { Files.move(move.getValue(), move.getKey()); }
				catch (IOException restoreFailure) { failure.addSuppressed(restoreFailure); }
			}
			throw failure;
		}
		return destination;
	}

	private static void validate(WaypointSaveCatalog.Save save) throws IOException {
		if (save == null || WaypointSaveCatalog.list().stream().noneMatch(found ->
			found.directory().equals(save.directory()) && found.kind() == save.kind())) {
			throw new IOException("This save is no longer available.");
		}
	}
}
