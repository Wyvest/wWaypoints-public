package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Owns clump open state, member restoration, and aggregate geometry queries. */
final class WaypointClumpState {
	private final WaypointManager manager;
	private final Map<String, ClumpData> clumpsById;
	private final Map<String, GroupData> groupsById;
	private final Map<String, String> groupIdByWaypointId;

	WaypointClumpState(
		WaypointManager manager,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, String> groupIdByWaypointId
	) {
		this.manager = manager;
		this.clumpsById = clumpsById;
		this.groupsById = groupsById;
		this.groupIdByWaypointId = groupIdByWaypointId;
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

	boolean unclump(Waypoint clumpWaypoint) {
		if (clumpWaypoint == null || clumpWaypoint.getType() != Waypoint.Type.CLUMP) {
			return false;
		}
		ClumpData data = clumpsById.get(clumpWaypoint.getId());
		if (data == null || data.size() == 0) {
			manager.removeWaypoint(clumpWaypoint);
			return true;
		}

		String clumpId = clumpWaypoint.getId();
		String groupId = manager.getGroupIdForWaypoint(clumpId);
		GroupData groupData = groupId != null ? groupsById.get(groupId) : null;
		int insertIndex = groupData != null ? groupData.indexOfMember(clumpId) : -1;
		manager.removeWaypoint(clumpWaypoint);

		ArrayList<String> restoredIds = new ArrayList<>();
		for (ClumpData.Member member : data.getMembersByPos().values()) {
			Waypoint restored = manager.createWaypoint(member.pos(), member.name(), member.color(), member.iconId(), false, Waypoint.Type.NORMAL);
			if (restored != null) {
				restored.setBlockModelShape(member.blockModelShape());
				restoredIds.add(restored.getId());
			}
		}
		if (groupId != null && !restoredIds.isEmpty()) {
			Waypoint group = manager.getById(groupId);
			GroupData currentGroup = groupsById.get(groupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP && currentGroup != null) {
				currentGroup.insertMembersAt(insertIndex >= 0 ? insertIndex : currentGroup.size(), restoredIds);
				for (String id : restoredIds) {
					groupIdByWaypointId.put(id, groupId);
				}
			}
		}
		return true;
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
		if (data == null || data.size() == 0) {
			return false;
		}
		int minX = Integer.MAX_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int maxY = Integer.MIN_VALUE;
		int maxZ = Integer.MIN_VALUE;
		for (ClumpData.Member member : data.getMembersByPos().values()) {
			BlockPos pos = member.pos();
			minX = Math.min(minX, pos.getX());
			minZ = Math.min(minZ, pos.getZ());
			maxX = Math.max(maxX, pos.getX());
			maxY = Math.max(maxY, pos.getY());
			maxZ = Math.max(maxZ, pos.getZ());
		}
		if (minX == Integer.MAX_VALUE) {
			return false;
		}
		out[0] = (minX + maxX) / 2.0;
		out[1] = maxY;
		out[2] = (minZ + maxZ) / 2.0;
		return true;
	}
}
