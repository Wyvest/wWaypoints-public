package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.WaypointDataRevision;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;

final class WaypointUndoSnapshotService {
	private WaypointUndoSnapshotService() {
	}

	static UndoState capture(
		WaypointManager manager,
		String selectedId,
		Set<String> multiSelectedIds,
		double listScroll,
		double detailsScroll,
		String searchText
	) {
		List<Waypoint> waypoints = new ArrayList<>();
		for (Waypoint wp : manager.getInternal()) {
			Waypoint copy = copyWaypoint(wp);
			if (copy != null) {
				waypoints.add(copy);
			}
		}

		Map<String, ClumpData> clumps = new HashMap<>();
		for (Map.Entry<String, ClumpData> e : manager.getClumpsByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			clumps.put(e.getKey(), copyClumpData(e.getValue()));
		}

		Map<String, GroupData> groups = new HashMap<>();
		for (Map.Entry<String, GroupData> e : manager.getGroupsByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			groups.put(e.getKey(), copyGroupData(e.getValue()));
		}

		Map<String, FolderData> folders = new HashMap<>();
		for (Map.Entry<String, FolderData> e : manager.getFoldersByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			folders.put(e.getKey(), copyFolderData(e.getValue()));
		}

		return new UndoState(
			waypoints,
			clumps,
			groups,
			folders,
			WaypointDataRevision.externalRevision(),
			selectedId,
			new HashSet<>(multiSelectedIds),
			listScroll,
			detailsScroll,
			searchText
		);
	}

	private static Waypoint copyWaypoint(Waypoint src) {
		if (src == null) {
			return null;
		}
		BlockPos pos = new BlockPos(src.getX(), src.getY(), src.getZ());
		Waypoint dst = new Waypoint(src.getId(), pos, src.getName(), src.getColor(), src.getIconId(), src.isLocked(), src.getType());
		dst.setColorHsv(src.getHueDeg(), src.getSaturation(), src.getValue());
		dst.setDisplayMode(src.getDisplayMode());
		dst.setLabelType(src.getLabelType());
		dst.setIconLabelMode(src.getIconLabelMode());
		dst.setHidden(src.isHidden());
		dst.setDynamicY(src.isDynamicY());
		dst.setDynamicYOffset(src.getDynamicYOffset());
		dst.setFolderNavigationKeybind(src.getFolderNavigationKeybind());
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

		dst.setAutoSupplyDrop(src.isAutoSupplyDrop());
		dst.setAutoPickWaypoint(src.isAutoPickWaypoint());
		dst.setDeathWaypoint(src.isDeathWaypoint());
		return dst;
	}

	private static ClumpData copyClumpData(ClumpData src) {
		ClumpData dst = new ClumpData(src.getId());
		dst.copyStorageBaselineFrom(src);
		dst.setOpen(src.isOpen());
		for (ClumpData.Member m : src.getMembersByPos().values()) {
			if (m == null || m.pos() == null) continue;
			BlockPos pos = new BlockPos(m.pos().getX(), m.pos().getY(), m.pos().getZ());
			dst.putMember(new ClumpData.Member(pos, m.name(), m.color(), m.iconId(), m.blockModelShape()));
		}
		return dst;
	}

	private static GroupData copyGroupData(GroupData src) {
		GroupData dst = new GroupData(src.getId());
		for (String id : src.getMemberIds()) {
			dst.addMember(id);
		}
		return dst;
	}

	private static FolderData copyFolderData(FolderData src) {
		FolderData dst = new FolderData(src.getId());
		for (String id : src.getMemberIds()) {
			dst.addMember(id);
		}
		return dst;
	}
}
