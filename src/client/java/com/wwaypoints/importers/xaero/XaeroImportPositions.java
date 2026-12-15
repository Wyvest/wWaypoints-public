package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Temporary lookup for one dimension. Only requested positions take space, even for large clumps. */
final class XaeroImportPositions {
	private final Map<BlockPos, Waypoint> occupied = new HashMap<>();

	XaeroImportPositions(WaypointManager manager, List<XaeroWaypointParser.Parsed> rows) {
		for (var row : rows) {
			if (row != null) occupied.put(position(row), null);
		}
		// Match WaypointManager.getWaypointAt. The first normal point wins over any overlapping clump.
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint.getType() == Waypoint.Type.NORMAL) occupied.replace(waypoint.getPosition(), null, waypoint);
		}
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint.getType() != Waypoint.Type.CLUMP) continue;
			ClumpData clump = manager.getClumpData(waypoint.getId());
			if (clump == null) continue;
			if (clump.size() < occupied.size()) {
				for (BlockPos pos : clump.getMembersByPos().keySet()) occupied.replace(pos, null, waypoint);
			} else {
				occupied.replaceAll((pos, existing) -> existing == null && clump.contains(pos) ? waypoint : existing);
			}
		}
	}

	static BlockPos position(XaeroWaypointParser.Parsed row) {
		return new BlockPos(row.x(), row.y() - 1, row.z());
	}

	Waypoint at(BlockPos pos) {
		return occupied.get(pos);
	}

	void added(Waypoint waypoint) {
		occupied.put(waypoint.getPosition(), waypoint);
	}
}
