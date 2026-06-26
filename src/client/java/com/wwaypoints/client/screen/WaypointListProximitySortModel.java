package com.wwaypoints.client.screen;

import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class WaypointListProximitySortModel {
	private WaypointListProximitySortModel() {
	}

	static boolean leafVisibleForSort(Waypoint leaf, boolean filterActive, Set<String> filteredIds) {
		if (leaf == null) {
			return false;
		}
		if (leaf.getType() != Waypoint.Type.NORMAL && leaf.getType() != Waypoint.Type.CLUMP) {
			return false;
		}
		if (WaypointListRules.isHiddenInList(leaf)) {
			return false;
		}
		return !filterActive || filteredIds.contains(leaf.getId());
	}

	static long leafDistanceSq(Waypoint leaf, BlockPos playerPos, WaypointManager manager, double[] clumpAverage) {
		if (leaf == null || playerPos == null) {
			return Long.MAX_VALUE;
		}
		if (leaf.getType() == Waypoint.Type.CLUMP && manager != null && manager.clumpAverageInto(leaf.getId(), clumpAverage)) {
			double dx = clumpAverage[0] - playerPos.getX();
			double dy = clumpAverage[1] - playerPos.getY();
			double dz = clumpAverage[2] - playerPos.getZ();
			double distSq = dx * dx + dy * dy + dz * dz;
			if (!Double.isFinite(distSq) || distSq >= (double) Long.MAX_VALUE) {
				return Long.MAX_VALUE;
			}
			return (long) Math.round(distSq);
		}
		BlockPos pos = leaf.getPosition();
		if (pos == null) {
			return Long.MAX_VALUE;
		}
		long dx = (long) pos.getX() - (long) playerPos.getX();
		long dy = (long) pos.getY() - (long) playerPos.getY();
		long dz = (long) pos.getZ() - (long) playerPos.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	static long groupMinLeafDistanceSq(
		String groupId,
		BlockPos playerPos,
		boolean filterActive,
		Set<String> visiting,
		WaypointManager manager,
		Set<String> filteredIds,
		double[] clumpAverage
	) {
		if (groupId == null || playerPos == null || manager == null) {
			return Long.MAX_VALUE;
		}
		if (visiting == null) {
			visiting = new HashSet<>();
		}
		if (!visiting.add(groupId)) {
			return Long.MAX_VALUE;
		}
		GroupData data = manager.getGroupData(groupId);
		long best = Long.MAX_VALUE;
		if (data != null) {
			for (String memberId : data.getMemberIds()) {
				if (memberId == null) continue;
				Waypoint member = manager.getById(memberId);
				if (member == null) continue;
				if (member.getType() == Waypoint.Type.GROUP) {
					long sub = groupMinLeafDistanceSq(member.getId(), playerPos, filterActive, visiting, manager, filteredIds, clumpAverage);
					if (sub < best) {
						best = sub;
					}
					continue;
				}
				if (!leafVisibleForSort(member, filterActive, filteredIds)) {
					continue;
				}
				long dist = leafDistanceSq(member, playerPos, manager, clumpAverage);
				if (dist < best) {
					best = dist;
				}
			}
		}
		visiting.remove(groupId);
		return best != Long.MAX_VALUE ? best : Long.MAX_VALUE;
	}

	static long distanceSqForList(Waypoint waypoint, BlockPos playerPos, boolean filterActive, WaypointManager manager, Set<String> filteredIds, double[] clumpAverage) {
		if (waypoint == null) {
			return Long.MAX_VALUE;
		}
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			return groupMinLeafDistanceSq(waypoint.getId(), playerPos, filterActive, new HashSet<>(), manager, filteredIds, clumpAverage);
		}
		return leafDistanceSq(waypoint, playerPos, manager, clumpAverage);
	}

	static Comparator<Waypoint> comparator(BlockPos playerPos, boolean filterActive, WaypointManager manager, Set<String> filteredIds, double[] clumpAverage) {
		BlockPos safe = playerPos != null ? playerPos : BlockPos.ZERO;
		return Comparator
			.comparingLong((Waypoint wp) -> distanceSqForList(wp, safe, filterActive, manager, filteredIds, clumpAverage))
			.thenComparing(Waypoint::getId);
	}

	static List<Waypoint> sortItems(List<Waypoint> items, BlockPos playerPos, boolean filterActive, WaypointManager manager, Set<String> filteredIds, double[] clumpAverage) {
		if (items == null || items.size() < 2) {
			return items;
		}
		List<Waypoint> sorted = new ArrayList<>(items);
		sorted.sort(comparator(playerPos, filterActive, manager, filteredIds, clumpAverage));
		return sorted;
	}
}







