package com.wwaypoints.client;

import com.wwaypoints.WaypointsMod;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Copies an address-based save once when a stable Realm location is first resolved. */
public final class WaypointWorldLocationMigration {
	private WaypointWorldLocationMigration() { }

	/**
	 * Returns the save to use now. After a failed copy that is still the old one: an empty Realm
	 * save would hide the player's waypoints and stop the next join from trying again.
	 */
	public static WaypointStorage.WorldLocation migrate(WaypointStorage.WorldLocation from, WaypointStorage.WorldLocation to) {
		return copyIfTargetEmpty(from, to) ? to : from;
	}

	/** False only when there was something to copy and it could not be copied completely. */
	static boolean copyIfTargetEmpty(WaypointStorage.WorldLocation from, WaypointStorage.WorldLocation to) {
		if (from == null || to == null || from.equals(to)) return true;
		Path src = ModPaths.worldDir(from.kind(), from.safeName());
		Path dst = ModPaths.worldDir(to.kind(), to.safeName());
		if (!hasWaypointFiles(src) || hasWaypointFiles(dst)) return true;
		Path staging = null;
		boolean published = false;
		try {
			staging = Files.createTempDirectory(Files.createDirectories(dst.getParent()), ".realm-copy-");
			Path complete = staging.resolve("complete");
			// Files already in the Realm folder are copied first, so the old save cannot replace them.
			if (Files.exists(dst)) copyMissing(dst, complete);
			copyMissing(src, complete);
			publish(complete, dst, staging.resolve("previous"));
			published = true;
			return true;
		} catch (IOException | UncheckedIOException error) {
			WaypointsMod.LOGGER.warn("Could not copy the waypoints to their new folder; using them from the old one", error);
			return false;
		} finally {
			// Keep the folder if the Realm's own files could not be moved back out of it.
			if (staging != null && (published || !Files.exists(staging.resolve("previous")))) removeStaging(staging);
		}
	}

	/** Renames the finished copy into place, so an interrupted copy never looks like a Realm save. */
	private static void publish(Path complete, Path dst, Path previous) throws IOException {
		boolean existed = Files.exists(dst);
		if (existed) Files.move(dst, previous);
		try {
			Files.move(complete, dst);
		} catch (IOException error) {
			if (existed) Files.move(previous, dst);
			throw error;
		}
	}

	private static boolean hasWaypointFiles(Path dir) {
		if (!Files.isDirectory(dir)) return false;
		try (var paths = Files.walk(dir, 2)) {
			return paths.anyMatch(path -> Files.isRegularFile(path)
				&& (path.getFileName().toString().endsWith(".json")
					|| path.getFileName().toString().endsWith(".json.bak")));
		} catch (IOException ignored) {
			return false;
		}
	}

	private static void copyMissing(Path srcRoot, Path dstRoot) throws IOException {
		try (var paths = Files.walk(srcRoot)) {
			for (Path path : paths.toList()) {
				Path dst = dstRoot.resolve(srcRoot.relativize(path));
				if (Files.isDirectory(path)) {
					Files.createDirectories(dst);
				} else if (Files.isRegularFile(path) && !Files.exists(dst)) {
					Files.copy(path, dst, StandardCopyOption.COPY_ATTRIBUTES);
				}
			}
		}
	}

	private static void removeStaging(Path staging) {
		try {
			FullBackupArchive.deleteTree(staging);
		} catch (IOException error) {
			WaypointsMod.LOGGER.warn("Could not remove the temporary Realm copy {}", staging.getFileName(), error);
		}
	}
}
