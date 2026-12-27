package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/** Air targets exist only for removal; they must never enter creation or clump-add paths. */
final class FloatingWaypointRemoval {
	private FloatingWaypointRemoval() {}

	static BlockPos find(WaypointManager manager, Vec3 from, Vec3 to,
		Predicate<BlockPos> isAir, Predicate<Waypoint> inScope) {
		BlockPos nearest = null;
		double nearestDistance = from.distanceToSqr(to);
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (!inScope.test(waypoint)) continue;
			Iterable<BlockPos> positions;
			if (waypoint.getType() == Waypoint.Type.NORMAL) {
				positions = java.util.List.of(waypoint.getPosition());
			} else if (waypoint.getType() == Waypoint.Type.CLUMP && manager.isClumpOpen(waypoint.getId())) {
				ClumpData data = manager.getClumpData(waypoint.getId());
				if (data == null) continue;
				positions = data.getMembersByPos().keySet();
			} else {
				continue;
			}
			for (BlockPos pos : positions) {
				AABB bounds = new AABB(pos);
				Vec3 hit = bounds.contains(from) ? from : bounds.clip(from, to).orElse(null);
				if (hit == null) continue;
				double distance = from.distanceToSqr(hit);
				if (distance < nearestDistance && isAir.test(pos)) {
					nearest = pos;
					nearestDistance = distance;
				}
			}
		}
		return nearest;
	}

	static boolean remove(WaypointManager manager, BlockPos pos, Predicate<Waypoint> inScope) {
		Waypoint waypoint = manager.getWaypointAt(pos);
		if (waypoint == null || manager.isLockedIncludingContainers(waypoint) || !inScope.test(waypoint)) return false;
		if (waypoint.getType() == Waypoint.Type.NORMAL) {
			manager.removeWaypoint(waypoint);
			return true;
		}
		if (waypoint.getType() != Waypoint.Type.CLUMP || !manager.isClumpOpen(waypoint.getId())) return false;
		if (manager.removeMemberFromClump(waypoint.getId(), pos) == null) return false;
		ClumpData data = manager.getClumpData(waypoint.getId());
		if (data == null || data.size() == 0) manager.removeWaypoint(waypoint);
		return true;
	}
}
