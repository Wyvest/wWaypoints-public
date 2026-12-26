package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFileEdit;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointStorage;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;

final class WaypointDimensionCopyService {
	private WaypointDimensionCopyService() {
	}

	static DimensionOption conversionTargetForWaypoint(Waypoint waypoint, DimensionOption currentDimension, DimensionOption viewedDimension) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return null;
		}
		if (currentDimension == viewedDimension) {
			return null;
		}
		if (isOverworld(currentDimension) && isNether(viewedDimension)) {
			return currentDimension;
		}
		if (isNether(currentDimension) && isOverworld(viewedDimension)) {
			return currentDimension;
		}
		return null;
	}

	static String conversionLabelForWaypoint(Waypoint waypoint, DimensionOption currentDimension, DimensionOption viewedDimension) {
		DimensionOption targetDimension = conversionTargetForWaypoint(waypoint, currentDimension, viewedDimension);
		if (targetDimension == null) {
			return null;
		}
		return isOverworld(targetDimension) ? "Convert to Overworld" : "Convert to Nether";
	}

	static DimensionOption dragDropConvertTarget(DimensionOption menuDimension) {
		if (menuDimension == DimensionOption.OVERWORLD) return DimensionOption.NETHER;
		if (menuDimension == DimensionOption.NETHER) return DimensionOption.OVERWORLD;
		return null;
	}

	private static boolean isOverworld(DimensionOption dimension) {
		return dimension != null && "minecraft:overworld".equals(dimension.dimensionId);
	}

	private static boolean isNether(DimensionOption dimension) {
		return dimension != null && "minecraft:the_nether".equals(dimension.dimensionId);
	}

	static String copyWaypointToConvertedDimension(
		Waypoint waypoint,
		DimensionOption targetDimension,
		WaypointManager manager,
		String worldId,
		Consumer<String> statusSink
	) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL || targetDimension == null) {
			return null;
		}
		if (manager.isLockedIncludingContainers(waypoint)) {
			Waypoint owner = manager.lockedContainerFor(waypoint);
			if (owner == null) {
				status(statusSink, "Waypoint is locked.");
			} else {
				String type = switch (owner.getType()) {
					case FOLDER -> "Folder";
					case GROUP -> "Group";
					default -> "Waypoint";
				};
				status(statusSink, type + " is locked.");
			}
			return null;
		}

		if (worldId == null || worldId.isBlank()) {
			status(statusSink, "World is not ready.");
			return null;
		}

		BlockPos targetPos = convertWaypointPositionToDimension(waypoint.getPosition(), targetDimension);
		if (targetPos == null) {
			status(statusSink, "Could not convert waypoint.");
			return null;
		}

		WaypointStorage.DimensionKey targetKey = WaypointStorage.DimensionKey.fromId(targetDimension.dimensionId);
		var edit = WaypointFileEdit.begin(worldId, targetKey.id, WaypointStorage.getActiveLocation());
		WaypointStorage.LoadResult loaded = edit == null ? null : WaypointStorage.loadForUpdate(worldId, targetKey);
		if (loaded == null) {
			status(statusSink, "Could not read " + targetDimension.label + " waypoints. Nothing was copied.");
			return null;
		}
		List<Waypoint> targetWaypoints = loaded.waypoints();
		if (hasWaypointAtPosition(targetWaypoints, loaded.clumpsById(), targetPos)) {
			status(statusSink, "That location already has a waypoint.");
			return null;
		}

		String newId = waypoint.getId();
		if (containsWaypointId(targetWaypoints, newId)) {
			do {
				newId = UUID.randomUUID().toString();
			} while (containsWaypointId(targetWaypoints, newId));
		}

		Waypoint converted = copyWaypointForConvertedDimension(
			waypoint,
			newId,
			targetPos,
			convertedWaypointName(waypoint.getName())
		);
		if (converted == null) {
			status(statusSink, "Could not convert waypoint.");
			return null;
		}

		targetWaypoints.add(converted);
		if (!edit.save(loaded, () -> true)) {
			status(statusSink, "Could not save the waypoint in " + targetDimension.label + ".");
			return null;
		}

		// The destination changed outside its editor. An older snapshot would erase the copy.
		WaypointUndoHistoryStore.invalidateDimension(targetDimension.dimensionId);
		status(statusSink, "Copied to " + targetDimension.label + ".");
		return newId;
	}

	private static void status(Consumer<String> statusSink, String message) {
		if (statusSink != null) {
			statusSink.accept(message);
		}
	}

	static Waypoint copyWaypointWithNewId(Waypoint src, String newId) {
		if (src == null || newId == null || newId.isBlank()) {
			return null;
		}
		Waypoint copy = new Waypoint(newId, src);
		// A new placement must not inherit a local shortcut, pending icon or arrival action.
		copy.clearFolderNavigationKeybind();
		copy.clearPendingBlockIconResolution();
		copy.clearDeleteOnArrivalOverride();
		return copy;
	}

	private static String convertedWaypointName(String name) {
		String base = name != null ? name.trim() : "";
		if (base.isEmpty()) {
			base = "Waypoint";
		}
		return base.endsWith(" (Converted)") ? base : (base + " (Converted)");
	}

	private static BlockPos convertWaypointPositionToDimension(BlockPos sourcePos, DimensionOption targetDimension) {
		if (sourcePos == null || targetDimension == null) {
			return sourcePos;
		}
		if (targetDimension == DimensionOption.OVERWORLD) {
			return new BlockPos(sourcePos.getX() * 8, sourcePos.getY(), sourcePos.getZ() * 8);
		}
		if (targetDimension == DimensionOption.NETHER) {
			return new BlockPos(Math.floorDiv(sourcePos.getX(), 8), sourcePos.getY(), Math.floorDiv(sourcePos.getZ(), 8));
		}
		return sourcePos;
	}

	static boolean hasWaypointAtPosition(List<Waypoint> waypoints, Map<String, ClumpData> clumpsById, BlockPos pos) {
		if (waypoints == null || pos == null) {
			return false;
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint == null) {
				continue;
			}
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			if (pos.equals(waypoint.getPosition())) {
				return true;
			}
			ClumpData clump = waypoint.getType() == Waypoint.Type.CLUMP && clumpsById != null
				? clumpsById.get(waypoint.getId()) : null;
			if (clump != null && clump.contains(pos)) {
				return true;
			}
		}
		return false;
	}

	private static boolean containsWaypointId(List<Waypoint> waypoints, String id) {
		if (waypoints == null || id == null || id.isBlank()) {
			return false;
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint != null && id.equals(waypoint.getId())) {
				return true;
			}
		}
		return false;
	}

	private static Waypoint copyWaypointForConvertedDimension(Waypoint src, String newId, BlockPos newPos, String newName) {
		Waypoint dst = copyWaypointWithNewId(src, newId);
		if (dst == null || newPos == null) {
			return dst;
		}
		dst.setPosition(newPos);
		dst.setName(newName);
		if (src.hasDeleteOnArrivalOverride()) {
			dst.setDeleteOnArrivalOverride(src.getDeleteOnArrivalOverride());
		} else {
			dst.clearDeleteOnArrivalOverride();
		}
		return dst;
	}
}
