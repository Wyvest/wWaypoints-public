package com.wwaypoints.client;

import com.wwaypoints.client.WaypointStorage.DimensionKey;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** Resolves waypoint data paths and owns compatibility copies between legacy layouts. */
final class WaypointStoragePaths {
	private WaypointStoragePaths() {
	}

	static Path getLegacyPath(String worldId) {
		return ModPaths.baseDir().resolve(worldId + ".json");
	}
	static Path getPath(String worldId, DimensionKey dimension) {
		return getPath(worldId, dimension, WaypointStorage.getActiveLocation());
	}

	static Path getPath(String worldId, DimensionKey dimension, WaypointStorage.WorldLocation loc) {
		DimensionKey dim = dimension != null ? dimension : DimensionKey.OVERWORLD;
		if (loc != null) {
			return ModPaths.worldDir(loc.kind(), loc.safeName()).resolve(ModPaths.dimensionFileName(dim.id));
		}
		Path dir = ModPaths.worldsDir().resolve(worldId);
		return dir.resolve(dim.fileName);
	}
	static Path getPathForDimensionId(String worldId, String dimensionId) {
		return getPathForDimensionId(worldId, dimensionId, WaypointStorage.getActiveLocation());
	}

	static Path getPathForDimensionId(String worldId, String dimensionId, WaypointStorage.WorldLocation loc) {
		Path directory = loc != null ? ModPaths.worldDir(loc.kind(), loc.safeName()) : ModPaths.worldsDir().resolve(worldId);
		return directory.resolve(dimensionFileName(loc, dimensionId));
	}

	static String dimensionFileName(WaypointStorage.WorldLocation loc, String dimensionId) {
		if (loc == null) {
			DimensionKey dim = DimensionKey.fromId(dimensionId);
			if (dim.id.equals(dimensionId)) return dim.fileName;
		} else {
			String own = WaypointDimensionSeparation.ownFileName(ModPaths.worldDir(loc.kind(), loc.safeName()), dimensionId);
			if (own != null) return own;
		}
		return ModPaths.dimensionFileName(dimensionId);
	}

	/** Before loading a dimension: stops it sharing a file with another dimension of this world. */
	static void separateDimension(String dimensionId, java.util.Collection<String> worldDimensions) {
		WaypointStorage.WorldLocation loc = WaypointStorage.getActiveLocation();
		if (loc != null) WaypointDimensionSeparation.separate(ModPaths.worldDir(loc.kind(), loc.safeName()), dimensionId, worldDimensions);
	}

	static List<String> listDimensionIdsForActiveLocation() {
		WaypointStorage.WorldLocation loc = WaypointStorage.getActiveLocation();
		if (loc == null) return List.of();
		Path dir = ModPaths.worldDir(loc.kind(), loc.safeName());
		if (!Files.isDirectory(dir)) return List.of();
		List<String> out = new ArrayList<>();
		try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
			stream.forEach(path -> {
				String name = path.getFileName().toString();
				if (!name.endsWith(".json") || name.endsWith(".tmp") || name.endsWith(".bak")) return;
				String stem = name.substring(0, name.length() - 5);
				String id;
				if ("minecraft_overworld".equals(stem)) id = "minecraft:overworld";
				else if ("minecraft_the_nether".equals(stem)) id = "minecraft:the_nether";
				else if ("minecraft_the_end".equals(stem)) id = "minecraft:the_end";
				else {
					int split = stem.indexOf('_');
					id = split > 0 ? stem.substring(0, split) + ":" + stem.substring(split + 1) : stem;
				}
				if (!out.contains(id)) out.add(id);
			});
		} catch (IOException ignored) {
		}
		return out;
	}
	static Path getLegacyWorldDirPath(String worldId, DimensionKey dimension) {
		Path dir = ModPaths.baseDir().resolve(worldId);
		return dir.resolve(dimension != null ? dimension.fileName : DimensionKey.OVERWORLD.fileName);
	}
	static Path getLegacyWorldsPath(String worldId, DimensionKey dimension) {
		Path dir = ModPaths.worldsDir().resolve(worldId);
		return dir.resolve(dimension != null ? dimension.fileName : DimensionKey.OVERWORLD.fileName);
	}
	static void prepareLegacyFiles(String worldId) {
		migrateLegacyWorldFolderIfNeeded(worldId);
		migrateLegacyToOverworldIfNeeded(worldId);
	}

	static void migrateLegacyWorldFolderIfNeeded(String worldId) {
		if (worldId == null || worldId.isBlank()) {
			return;
		}
		Path legacyDir = ModPaths.baseDir().resolve(worldId);
		Path newDir = ModPaths.worldsDir().resolve(worldId);
		if (!Files.exists(legacyDir) || Files.exists(newDir)) {
			return;
		}
		try {
			Files.createDirectories(newDir);
		} catch (IOException ignored) {
		}
		try {
			Files.walk(legacyDir).forEach(p -> {
				try {
					Path rel = legacyDir.relativize(p);
					Path dst = newDir.resolve(rel);
					if (Files.isDirectory(p)) {
						Files.createDirectories(dst);
					} else {
						try {
							Files.createDirectories(dst.getParent());
						} catch (IOException ignored) {
						}
						Files.copy(p, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
					}
				} catch (Exception ignored) {
				}
			});
		} catch (Exception ignored) {
		}
	}

	static void migrateLegacyToOverworldIfNeeded(String worldId) {
		if (worldId == null || worldId.isBlank()) {
			return;
		}
		Path legacy = getLegacyPath(worldId);
		Path overworld = getLegacyWorldsPath(worldId, DimensionKey.OVERWORLD);
		if (!Files.exists(legacy) || Files.exists(overworld)) {
			return;
		}
		try {
			Files.createDirectories(overworld.getParent());
		} catch (IOException ignored) {
		}
		try {
			Files.copy(legacy, overworld, StandardCopyOption.COPY_ATTRIBUTES);
		} catch (IOException ignored) {
		}
	}

	static boolean hasData(String worldId, DimensionKey dimension) {
		if (worldId == null || worldId.isBlank()) {
			return false;
		}
		DimensionKey dim = dimension != null ? dimension : DimensionKey.OVERWORLD;

		// Current location
		if (Files.exists(getPath(worldId, dim))) {
			return true;
		}
		// Legacy worlds folder
		if (Files.exists(getLegacyWorldsPath(worldId, dim))) {
			return true;
		}
		// Legacy per-world folder
		if (Files.exists(getLegacyWorldDirPath(worldId, dim))) {
			return true;
		}
		// Legacy overworld flat file
		if (dim == DimensionKey.OVERWORLD && Files.exists(getLegacyPath(worldId))) {
			return true;
		}
		return false;
	}

}
