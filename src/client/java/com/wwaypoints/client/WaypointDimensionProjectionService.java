package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

public final class WaypointDimensionProjectionService {
	public static final String OVERWORLD = "minecraft:overworld";
	public static final String NETHER = "minecraft:the_nether";

	private WaypointDimensionProjectionService() {
	}

	public static boolean canProject(String sourceDimensionId, String targetDimensionId) {
		return (OVERWORLD.equals(sourceDimensionId) && NETHER.equals(targetDimensionId))
			|| (NETHER.equals(sourceDimensionId) && OVERWORLD.equals(targetDimensionId));
	}

	public static WaypointManager projectManager(WaypointManager sourceManager, String sourceDimensionId, String targetDimensionId) {
		if (sourceManager == null || !canProject(sourceDimensionId, targetDimensionId)) {
			return null;
		}

		List<Waypoint> projectedWaypoints = new ArrayList<>();
		for (Waypoint waypoint : sourceManager.getInternal()) {
			Waypoint copy = copyWaypoint(waypoint, projectPosition(waypoint != null ? waypoint.getPosition() : null, sourceDimensionId, targetDimensionId));
			if (copy != null) {
				projectedWaypoints.add(copy);
			}
		}

		Map<String, ClumpData> projectedClumps = new HashMap<>();
		for (Map.Entry<String, ClumpData> entry : sourceManager.getClumpsByIdInternal().entrySet()) {
			if (entry.getKey() == null || entry.getValue() == null) {
				continue;
			}
			Waypoint clumpWaypoint = sourceManager.getById(entry.getKey());
			projectedClumps.put(entry.getKey(), projectClumpData(entry.getValue(), clumpWaypoint, sourceDimensionId, targetDimensionId));
		}

		WaypointManager projected = new WaypointManager();
		projected.replaceAll(
			projectedWaypoints,
			projectedClumps,
			copyGroups(sourceManager.getGroupsByIdInternal()),
			copyFolders(sourceManager.getFoldersByIdInternal())
		);
		return projected;
	}

	public static BlockPos projectPosition(BlockPos sourcePos, String sourceDimensionId, String targetDimensionId) {
		if (sourcePos == null || !canProject(sourceDimensionId, targetDimensionId)) {
			return sourcePos;
		}
		if (OVERWORLD.equals(sourceDimensionId) && NETHER.equals(targetDimensionId)) {
			return new BlockPos(Math.floorDiv(sourcePos.getX(), 8), sourcePos.getY(), Math.floorDiv(sourcePos.getZ(), 8));
		}
		return new BlockPos(saturatingMultiplyByEight(sourcePos.getX()), sourcePos.getY(), saturatingMultiplyByEight(sourcePos.getZ()));
	}

	static BlockPos projectClumpMemberPosition(BlockPos sourceOrigin, BlockPos projectedOrigin, BlockPos sourceMemberPos) {
		if (sourceOrigin == null || projectedOrigin == null || sourceMemberPos == null) {
			return sourceMemberPos;
		}
		int dx = sourceMemberPos.getX() - sourceOrigin.getX();
		int dy = sourceMemberPos.getY() - sourceOrigin.getY();
		int dz = sourceMemberPos.getZ() - sourceOrigin.getZ();
		return new BlockPos(projectedOrigin.getX() + dx, projectedOrigin.getY() + dy, projectedOrigin.getZ() + dz);
	}

	private static int saturatingMultiplyByEight(int value) {
		long scaled = (long) value * 8L;
		if (scaled > Integer.MAX_VALUE) {
			return Integer.MAX_VALUE;
		}
		if (scaled < Integer.MIN_VALUE) {
			return Integer.MIN_VALUE;
		}
		return (int) scaled;
	}

	private static Waypoint copyWaypoint(Waypoint src, BlockPos projectedPos) {
		if (src == null) {
			return null;
		}
		BlockPos safePos = projectedPos != null ? projectedPos : src.getPosition();
		Waypoint dst = new Waypoint(src.getId(), safePos, src.getName(), src.getColor(), src.getIconId(), src.isLocked(), src.getType());
		dst.setColorHsv(src.getHueDeg(), src.getSaturation(), src.getValue());
		dst.setDisplayMode(src.getDisplayMode());
		dst.setLabelType(src.getLabelType());
		dst.setIconLabelMode(src.getIconLabelMode());
		dst.setHidden(src.isHidden());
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
		if (src.hasDeleteOnArrivalOverride()) dst.setDeleteOnArrivalOverride(src.getDeleteOnArrivalOverride());
		if (src.hasPendingBlockIconResolution()) dst.setPendingBlockIconResolution(true);

		dst.setAutoSupplyDrop(src.isAutoSupplyDrop());
		dst.setAutoPickWaypoint(src.isAutoPickWaypoint());
		dst.setDeathWaypoint(src.isDeathWaypoint());
		return dst;
	}

	private static ClumpData projectClumpData(ClumpData source, Waypoint clumpWaypoint, String sourceDimensionId, String targetDimensionId) {
		ClumpData projected = new ClumpData(source.getId());
		projected.setOpen(source.isOpen());

		BlockPos sourceOrigin = clumpWaypoint != null ? clumpWaypoint.getPosition() : firstMemberPos(source);
		BlockPos projectedOrigin = projectPosition(sourceOrigin, sourceDimensionId, targetDimensionId);
		for (ClumpData.Member member : source.getMembersByPos().values()) {
			if (member == null || member.pos() == null) {
				continue;
			}
			BlockPos memberPos = projectClumpMemberPosition(sourceOrigin, projectedOrigin, member.pos());
			projected.putMember(new ClumpData.Member(memberPos, member.name(), member.color(), member.iconId(), member.blockModelShape()));
		}
		return projected;
	}

	private static BlockPos firstMemberPos(ClumpData source) {
		if (source == null) {
			return null;
		}
		for (ClumpData.Member member : source.getMembersByPos().values()) {
			if (member != null && member.pos() != null) {
				return member.pos();
			}
		}
		return null;
	}

	private static Map<String, GroupData> copyGroups(Map<String, GroupData> source) {
		Map<String, GroupData> copy = new HashMap<>();
		for (Map.Entry<String, GroupData> entry : source.entrySet()) {
			if (entry.getKey() == null || entry.getValue() == null) {
				continue;
			}
			GroupData group = new GroupData(entry.getValue().getId());
			for (String memberId : entry.getValue().getMemberIds()) {
				group.addMember(memberId);
			}
			copy.put(entry.getKey(), group);
		}
		return copy;
	}

	private static Map<String, FolderData> copyFolders(Map<String, FolderData> source) {
		Map<String, FolderData> copy = new HashMap<>();
		for (Map.Entry<String, FolderData> entry : source.entrySet()) {
			if (entry.getKey() == null || entry.getValue() == null) {
				continue;
			}
			FolderData folder = new FolderData(entry.getValue().getId());
			for (String memberId : entry.getValue().getMemberIds()) {
				folder.addMember(memberId);
			}
			copy.put(entry.getKey(), folder);
		}
		return copy;
	}
}
