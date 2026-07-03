package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
		WaypointStorage.LoadResult loaded = WaypointStorage.load(worldId, targetKey);
		List<Waypoint> targetWaypoints = new ArrayList<>(loaded.waypoints());
		if (hasWaypointAtPosition(targetWaypoints, targetPos)) {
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
		WaypointStorage.save(
			worldId,
			targetKey,
			targetWaypoints,
			new HashMap<>(loaded.clumpsById()),
			new HashMap<>(loaded.groupsById()),
			new HashMap<>(loaded.foldersById()),
			new HashSet<>(loaded.foldedGroupIds()),
			new HashSet<>(loaded.foldedFolderIds()),
			loaded.waypointMenuNavStack() != null ? new ArrayList<>(loaded.waypointMenuNavStack()) : null
		);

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
		BlockPos pos = new BlockPos(src.getX(), src.getY(), src.getZ());
		Waypoint dst = new Waypoint(newId, pos, src.getName(), src.getColor(), src.getIconId(), src.isLocked(), src.getType());
		dst.setColorHsv(src.getHueDeg(), src.getSaturation(), src.getValue());
		dst.setDisplayMode(src.getDisplayMode());
		dst.setLabelType(src.getLabelType());
		dst.setIconLabelMode(src.getIconLabelMode());
		dst.setHidden(src.isHidden());
		dst.setDynamicY(src.isDynamicY());
		dst.setDynamicYOffset(src.getDynamicYOffset());
		dst.setSourcePresetId(src.getSourcePresetId());
		dst.setLabelComposition(LabelCompositions.deepCopy(src.getLabelComposition()));
		dst.setLabelGlobals(LabelGlobals.copy(src.getLabelGlobals()));
		dst.setBlockModelShape(src.getBlockModelShape());

		if (src.hasOutlineOpacityPercentOverride()) dst.setOutlineOpacityPercentOverride(src.getOutlineOpacityPercentOverride());
		if (src.hasFillOpacityPercentOverride()) dst.setFillOpacityPercentOverride(src.getFillOpacityPercentOverride());
		if (src.hasOutlineThicknessOverride()) dst.setOutlineThicknessOverride(src.getOutlineThicknessOverride());
		if (src.hasIconScaleOverride()) dst.setIconScaleOverride(src.getIconScaleOverride());
		if (src.hasShowDistanceOverride()) dst.setShowDistanceOverride(src.getShowDistanceOverride());
		if (src.hasRenderThroughWallsOverride()) dst.setRenderThroughWallsOverride(src.getRenderThroughWallsOverride());
		if (src.hasLabelFadeRangeOverride()) dst.setLabelFadeRangeOverride(src.getLabelFadeStartBlocksOverride(), src.getLabelFadeEndBlocksOverride());
		if (src.getType() == Waypoint.Type.GROUP && src.hasGroupCollapseDistanceOverride()) dst.setGroupCollapseDistanceOverride(src.getGroupCollapseDistanceOverride());

		dst.setAutoSupplyDrop(src.isAutoSupplyDrop());
		dst.setAutoPickWaypoint(src.isAutoPickWaypoint());
		dst.setDeathWaypoint(src.isDeathWaypoint());
		return dst;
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

	private static boolean hasWaypointAtPosition(List<Waypoint> waypoints, BlockPos pos) {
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
