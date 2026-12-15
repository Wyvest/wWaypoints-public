package com.wwaypoints.client;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class WaypointSortService {
	private WaypointSortService() {
	}

	static boolean sortAll(WaypointManager manager, ModConfig.WaypointMenuSortOrder order, BlockPos playerPosition) {
		if (!isAutomatic(order)) {
			return false;
		}
		BlockPos origin = playerPosition != null ? playerPosition : BlockPos.ZERO;
		Comparator<Waypoint> comparator = comparator(manager, order, origin);
		boolean changed = sortGroupMembers(manager, order, origin);
		List<Waypoint> waypoints = manager.getInternal();
		List<Waypoint> pinnedFolders = new ArrayList<>();
		List<Waypoint> sortable = new ArrayList<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint == null
				|| manager.getGroupIdForWaypoint(waypoint.getId()) != null
				|| manager.getFolderIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			if (order == ModConfig.WaypointMenuSortOrder.PROXIMITY && waypoint.getType() == Waypoint.Type.FOLDER) {
				pinnedFolders.add(waypoint);
			} else {
				sortable.add(waypoint);
			}
		}
		sortable.sort(comparator);
		List<Waypoint> ordered = new ArrayList<>(pinnedFolders.size() + sortable.size());
		ordered.addAll(pinnedFolders);
		ordered.addAll(sortable);
		int next = 0;
		for (int i = 0; i < waypoints.size() && next < ordered.size(); i++) {
			Waypoint current = waypoints.get(i);
			if (current == null
				|| manager.getGroupIdForWaypoint(current.getId()) != null
				|| manager.getFolderIdForWaypoint(current.getId()) != null) {
				continue;
			}
			Waypoint replacement = ordered.get(next++);
			if (current != replacement) {
				waypoints.set(i, replacement);
				changed = true;
			}
		}
		return changed;
	}

	static boolean sortGroupMembers(WaypointManager manager, ModConfig.WaypointMenuSortOrder order, BlockPos playerPosition) {
		if (!isAutomatic(order)) {
			return false;
		}
		BlockPos origin = playerPosition != null ? playerPosition : BlockPos.ZERO;
		Comparator<Waypoint> comparator = comparator(manager, order, origin);
		boolean changed = false;
		for (GroupData group : manager.getGroupsByIdInternal().values()) {
			if (group == null || group.getMemberIds().size() < 2) {
				continue;
			}
			List<String> ids = new ArrayList<>(group.getMemberIds());
			ids.sort((leftId, rightId) -> compareIds(manager, comparator, leftId, rightId));
			changed |= group.setMemberOrder(ids);
		}
		return changed;
	}

	private static boolean isAutomatic(ModConfig.WaypointMenuSortOrder order) {
		return order != null && order != ModConfig.WaypointMenuSortOrder.CUSTOM;
	}

	private static int compareIds(WaypointManager manager, Comparator<Waypoint> comparator, String leftId, String rightId) {
		Waypoint left = manager.getById(leftId);
		Waypoint right = manager.getById(rightId);
		if (left == null) return right == null ? 0 : 1;
		if (right == null) return -1;
		return comparator.compare(left, right);
	}

	private static Comparator<Waypoint> comparator(
		WaypointManager manager,
		ModConfig.WaypointMenuSortOrder order,
		BlockPos origin
	) {
		if (order == ModConfig.WaypointMenuSortOrder.PROXIMITY) {
			return new WaypointProximityOrder(manager, origin, new double[3], member -> true);
		}
		return (left, right) -> {
			int typeComparison = Integer.compare(typeOrder(left), typeOrder(right));
			if (typeComparison != 0) return typeComparison;
			int nameComparison = compareNatural(sortName(manager, left), sortName(manager, right));
			return nameComparison != 0 ? nameComparison : left.getId().compareTo(right.getId());
		};
	}

	private static int typeOrder(Waypoint waypoint) {
		return waypoint != null && waypoint.getType() == Waypoint.Type.FOLDER ? 0 : 1;
	}

	private static String sortName(WaypointManager manager, Waypoint waypoint) {
		if (waypoint == null) return "";
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			return manager.getClumpDisplayName(waypoint).trim();
		}
		return waypoint.getName() != null ? waypoint.getName().trim() : "";
	}

	static int compareNatural(String left, String right) {
		String a = left != null ? left : "";
		String b = right != null ? right : "";
		int ai = 0;
		int bi = 0;
		while (ai < a.length() || bi < b.length()) {
			if (ai >= a.length()) return -1;
			if (bi >= b.length()) return 1;
			char ac = a.charAt(ai);
			char bc = b.charAt(bi);
			if (isAsciiDigit(ac) && isAsciiDigit(bc)) {
				int aEnd = digitEnd(a, ai);
				int bEnd = digitEnd(b, bi);
				String aNumber = a.substring(ai, aEnd);
				String bNumber = b.substring(bi, bEnd);
				int comparison = compareNumberText(aNumber, bNumber);
				if (comparison != 0) return comparison;
				ai = aEnd;
				bi = bEnd;
				continue;
			}
			int comparison = Character.compare(Character.toUpperCase(ac), Character.toUpperCase(bc));
			if (comparison != 0) return comparison;
			ai++;
			bi++;
		}
		return 0;
	}

	private static int digitEnd(String value, int start) {
		int end = start;
		while (end < value.length() && isAsciiDigit(value.charAt(end))) end++;
		return end;
	}

	private static boolean isAsciiDigit(char value) {
		return value >= '0' && value <= '9';
	}

	private static int compareNumberText(String left, String right) {
		String leftCore = stripLeadingZeroes(left);
		String rightCore = stripLeadingZeroes(right);
		int lengthComparison = Integer.compare(leftCore.length(), rightCore.length());
		if (lengthComparison != 0) return lengthComparison;
		int valueComparison = leftCore.compareTo(rightCore);
		return valueComparison != 0 ? valueComparison : Integer.compare(left.length(), right.length());
	}

	private static String stripLeadingZeroes(String value) {
		int start = 0;
		while (start < value.length() && value.charAt(start) == '0') start++;
		return value.substring(start);
	}
}
