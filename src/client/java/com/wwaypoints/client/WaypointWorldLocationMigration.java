package com.wwaypoints.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Copies an address-based save once when a stable Realm location is first resolved. */
public final class WaypointWorldLocationMigration {
	private WaypointWorldLocationMigration() { }

	public static void copyIfTargetEmpty(WaypointStorage.WorldLocation from, WaypointStorage.WorldLocation to) {
		if (from == null || to == null || from.equals(to)) return;
		Path src = ModPaths.worldDir(from.kind(), from.safeName());
		Path dst = ModPaths.worldDir(to.kind(), to.safeName());
		if (!hasWaypointFiles(src) || hasWaypointFiles(dst)) return;
		try (var paths = Files.walk(src)) {
			paths.forEach(path -> copyPath(src, dst, path));
		} catch (IOException ignored) {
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

	private static void copyPath(Path srcRoot, Path dstRoot, Path path) {
		try {
			Path dst = dstRoot.resolve(srcRoot.relativize(path));
			if (Files.isDirectory(path)) {
				Files.createDirectories(dst);
			} else if (Files.isRegularFile(path) && !Files.exists(dst)) {
				Files.createDirectories(dst.getParent());
				Files.copy(path, dst, StandardCopyOption.COPY_ATTRIBUTES);
			}
		} catch (IOException ignored) {
		}
	}
}
