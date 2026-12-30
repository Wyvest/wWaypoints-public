package com.wwaypoints.client;

import com.wwaypoints.WaypointsMod;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Different worlds can clean up to the same folder name, such as "North Base" and "North_Base".
 * Nothing records which of them wrote an existing shared folder, so that folder is never moved or
 * changed. The world being opened gets its own folder with a full copy, and the last one keeps
 * using the shared folder.
 */
final class WaypointSaveSeparation {
	private WaypointSaveSeparation() { }

	static String ownName(String sharedName, String identity) {
		return sharedName + "-" + ModPaths.shortHash(identity);
	}

	/** The folder in use now, without creating anything. */
	static WaypointStorage.WorldLocation current(ModPaths.WorldKind kind, String sharedName, String identity) {
		var own = new WaypointStorage.WorldLocation(kind, ownName(sharedName, identity));
		return Files.isDirectory(directory(own)) ? own : new WaypointStorage.WorldLocation(kind, sharedName);
	}

	static WaypointStorage.WorldLocation currentWorld(Path folder) {
		return current(ModPaths.WorldKind.SINGLEPLAYER, sharedName(folder), worldName(folder));
	}

	/** Only acts when another Minecraft world that needs the same waypoint folder really exists. */
	static void separateWorld(Path folder) {
		String name = worldName(folder);
		String sharedName = sharedName(folder);
		List<String> others = new ArrayList<>();
		try (DirectoryStream<Path> worlds = Files.newDirectoryStream(folder.toAbsolutePath().normalize().getParent())) {
			for (Path world : worlds) {
				String other = world.getFileName().toString();
				if (!other.equals(name) && sameFolder(ModPaths.WorldKind.SINGLEPLAYER, sharedName, other)
					&& Files.isRegularFile(world.resolve("level.dat"))) others.add(other);
			}
		} catch (IOException | DirectoryIteratorException error) {
			WaypointsMod.LOGGER.warn("Could not check for worlds that share a waypoint folder", error);
			return;
		}
		separate(ModPaths.WorldKind.SINGLEPLAYER, sharedName, name, name, others, neverPlayed(folder));
	}

	/** Paths compare the way their file system does, so names that differ only in case count on Windows. */
	static boolean sameFolder(ModPaths.WorldKind kind, String sharedName, String otherName) {
		return ModPaths.worldDir(kind, otherName).equals(ModPaths.worldDir(kind, sharedName));
	}

	/**
	 * @param others identities known to exist that use the same shared name
	 * @param startEmpty true only if nothing in the shared folder can belong to this world
	 */
	static void separate(ModPaths.WorldKind kind, String sharedName, String identity, String title,
		Collection<String> others, boolean startEmpty) {
		var shared = new WaypointStorage.WorldLocation(kind, sharedName);
		var own = new WaypointStorage.WorldLocation(kind, ownName(sharedName, identity));
		Path directory = directory(own);
		if (Files.isDirectory(directory)) return;
		if (others.isEmpty()) return;
		// Once every other world has moved out, the shared folder belongs to this one, unless it is brand new.
		if (!startEmpty && others.stream().allMatch(other -> Files.isDirectory(directory(
			new WaypointStorage.WorldLocation(kind, ownName(sharedName, other)))))) return;
		if (!startEmpty && Files.exists(directory(shared))) {
			// Stay in the shared folder unless the whole copy is in place, so nothing goes missing.
			if (!WaypointWorldLocationMigration.copyIfTargetEmpty(shared, own) || !Files.isDirectory(directory)) return;
		}
		try {
			Files.createDirectories(directory);
		} catch (IOException error) {
			WaypointsMod.LOGGER.warn("Could not create a separate waypoint folder {}", directory.getFileName(), error);
			return;
		}
		WaypointsMod.LOGGER.info("Another world also uses the waypoint folder {}; this one now uses {}",
			shared.safeName(), own.safeName());
		try {
			WaypointSaveLabels.rename(directory, title);
		} catch (IOException | RuntimeException error) {
			WaypointsMod.LOGGER.warn("Could not name the waypoint folder {}", directory.getFileName(), error);
		}
	}

	private static Path directory(WaypointStorage.WorldLocation location) {
		return ModPaths.worldDir(location.kind(), location.safeName());
	}

	/** Must stay exactly what earlier versions used, or existing waypoints would not be found. */
	private static String sharedName(Path folder) {
		return ModPaths.sanitizeForFilename(folder.getFileName().toString());
	}

	/** The name on disk. Windows also opens a world whose name was typed in another case. */
	private static String worldName(Path folder) {
		try {
			return folder.toRealPath(LinkOption.NOFOLLOW_LINKS).getFileName().toString();
		} catch (IOException error) {
			return folder.getFileName().toString();
		}
	}

	/** Minecraft creates this folder with the world and fills it on the first save after a player joined. */
	private static boolean neverPlayed(Path folder) {
		boolean found = false;
		for (String name : List.of("players/data", "playerdata")) {
			Path players = folder.resolve(name);
			if (!Files.exists(players)) continue;
			try (var files = Files.list(players)) {
				if (files.findAny().isPresent()) return false;
				found = true;
			} catch (IOException error) {
				return false;
			}
		}
		return found;
	}
}
