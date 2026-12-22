package com.wwaypoints.client;

import java.util.Map;
import net.minecraft.core.BlockPos;

/** Owns clump open state and aggregate geometry queries. */
final class WaypointClumpState {
	private final WaypointManager manager;
	private final Map<String, ClumpData> clumpsById;

	WaypointClumpState(WaypointManager manager, Map<String, ClumpData> clumpsById) {
		this.manager = manager;
		this.clumpsById = clumpsById;
	}

	ClumpData.Member removeMember(String clumpId, BlockPos pos) {
		ClumpData data = clumpId != null && pos != null ? clumpsById.get(clumpId) : null;
		return data != null ? data.removeMember(pos) : null;
	}

	boolean isOpen(String clumpId) {
		Waypoint clump = manager.getById(clumpId);
		if (clump != null && clump.getType() == Waypoint.Type.CLUMP && clump.isLocked()) {
			return false;
		}
		ClumpData data = clumpsById.get(clumpId);
		return data != null && data.isOpen();
	}

	void setOpen(String clumpId, boolean open) {
		Waypoint clump = manager.getById(clumpId);
		if (clump != null && clump.getType() == Waypoint.Type.CLUMP && clump.isLocked()) {
			open = false;
		}
		ClumpData data = clumpsById.get(clumpId);
		if (data != null) {
			data.setOpen(open);
		}
	}

	void syncAppearance(String clumpId, int color, String iconId) {
		ClumpData data = clumpsById.get(clumpId);
		if (data == null) {
			return;
		}
		data.setAllColor(color);
		if (iconId != null && !iconId.isBlank()) {
			data.setAllIcon(iconId);
		}
	}

	double[] average(String clumpId) {
		double[] result = new double[3];
		return averageInto(clumpId, result) ? result : null;
	}

	boolean averageInto(String clumpId, double[] out) {
		if (out == null || out.length < 3) {
			return false;
		}
		ClumpData data = clumpsById.get(clumpId);
		return data != null && data.centerInto(out);
	}
}
