package com.wwaypoints.client;

import com.wwaypoints.WaypointsMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dimensions such as "example:moon/base" and "example:moon_base" clean up to the same file name.
 * As with worlds, the shared file is never moved or changed: the dimension being opened gets its own
 * file with a full copy, and the last one keeps using the shared file.
 */
final class WaypointDimensionSeparation {
	private WaypointDimensionSeparation() { }

	/** The separate file name of this dimension, or null if it uses the ordinary one. */
	static String ownFileName(Path directory, String dimensionId) {
		if (dimensionId == null || dimensionId.isBlank() || vanilla(dimensionId)) return null;
		String name = ownName(dimensionId);
		Path own = directory.resolve(name);
		return Files.exists(own) || WaypointStorage.readableBackup(own) != null ? name : null;
	}

	/** @param worldDimensions every dimension the current world or server really has */
	static void separate(Path directory, String dimensionId, Collection<String> worldDimensions) {
		if (vanilla(dimensionId) || !worldDimensions.contains(dimensionId)) return;
		String sharedName = ModPaths.dimensionFileName(dimensionId);
		boolean sharedWithAnother = worldDimensions.stream().anyMatch(other -> !other.equals(dimensionId)
			&& ModPaths.dimensionFileName(other).equals(sharedName) && ownFileName(directory, other) == null);
		if (!sharedWithAnother || ownFileName(directory, dimensionId) != null) return;

		Path shared = directory.resolve(sharedName);
		Path own = directory.resolve(ownName(dimensionId));
		Path source = WaypointSaveValidation.isLoadable(shared) ? shared : WaypointStorage.readableBackup(shared);
		if (source == null) {
			// A damaged file may still be repaired by hand, so it must not look like an empty dimension.
			if (!Files.notExists(shared)) return;
			WaypointStorageWriter.write(own, WaypointStorageSerializer.buildRoot(List.of(), Map.of(), Map.of(), Map.of(),
				Set.of(), Set.of(), List.of()));
			return;
		}
		Path staged = own.resolveSibling(own.getFileName() + ".tmp");
		try {
			Files.copy(source, staged, StandardCopyOption.REPLACE_EXISTING);
			Files.move(staged, own);
			WaypointsMod.LOGGER.info("Another dimension also uses {}; {} now uses {}", sharedName, dimensionId, own.getFileName());
		} catch (IOException error) {
			WaypointsMod.LOGGER.warn("Could not give {} its own waypoint file; it still uses {}", dimensionId, sharedName, error);
		}
	}

	private static String ownName(String dimensionId) {
		String shared = ModPaths.dimensionFileName(dimensionId);
		String id = dimensionId.trim().toLowerCase(java.util.Locale.ROOT);
		return WaypointSaveSeparation.ownName(shared.substring(0, shared.length() - ".json".length()), id) + ".json";
	}

	private static boolean vanilla(String dimensionId) {
		return WaypointStorage.DimensionKey.fromId(dimensionId).id.equals(dimensionId);
	}
}
