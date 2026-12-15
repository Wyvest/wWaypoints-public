package com.wwaypoints.client;

import net.minecraft.core.BlockPos;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** A single sort or list rebuild. Group distances depend on player position, visibility and the query. */
public final class WaypointProximityOrder implements Comparator<Waypoint> {
	private final WaypointManager manager;
	private final BlockPos origin;
	private final Predicate<Waypoint> includeGroupMember;
	private final double[] clumpAverage;
	private Map<String, Long> groupDistances;

	public WaypointProximityOrder(WaypointManager manager, BlockPos origin, double[] clumpAverage,
		Predicate<Waypoint> includeGroupMember) {
		this.manager = manager;
		this.origin = origin != null ? origin : BlockPos.ZERO;
		this.clumpAverage = clumpAverage;
		this.includeGroupMember = includeGroupMember;
	}

	@Override
	public int compare(Waypoint left, Waypoint right) {
		int order = Long.compare(distanceSq(left), distanceSq(right));
		return order != 0 ? order : left.getId().compareTo(right.getId());
	}

	private long distanceSq(Waypoint waypoint) {
		if (waypoint.getType() == Waypoint.Type.GROUP) return groupDistanceSq(waypoint.getId());
		if (waypoint.getType() == Waypoint.Type.CLUMP && manager.clumpAverageInto(waypoint.getId(), clumpAverage)) {
			double dx = clumpAverage[0] - origin.getX();
			double dy = clumpAverage[1] - origin.getY();
			double dz = clumpAverage[2] - origin.getZ();
			double value = dx * dx + dy * dy + dz * dz;
			return Double.isFinite(value) && value < Long.MAX_VALUE ? Math.round(value) : Long.MAX_VALUE;
		}
		BlockPos position = waypoint.getPosition();
		if (position == null) return Long.MAX_VALUE;
		long dx = (long) position.getX() - origin.getX();
		long dy = (long) position.getY() - origin.getY();
		long dz = (long) position.getZ() - origin.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	private long groupDistanceSq(String id) {
		if (groupDistances == null) groupDistances = new HashMap<>();
		Long known = groupDistances.get(id);
		if (known != null) return known;
		// An invalid back edge cannot recurse while this group is being evaluated.
		groupDistances.put(id, Long.MAX_VALUE);
		long best = Long.MAX_VALUE;
		GroupData group = manager.getGroupData(id);
		if (group != null) {
			for (String memberId : group.getMemberIds()) {
				Waypoint member = manager.getById(memberId);
				if (member == null || member.getType() == Waypoint.Type.FOLDER) continue;
				if (member.getType() != Waypoint.Type.GROUP && !includeGroupMember.test(member)) continue;
				best = Math.min(best, distanceSq(member));
			}
		}
		groupDistances.put(id, best);
		return best;
	}
}
