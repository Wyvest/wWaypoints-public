package com.wwaypoints.client.screen;

import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;

import java.util.List;

final class WaypointListFormat {
	private WaypointListFormat() {
	}

	static String waypointLabel(Waypoint waypoint, WaypointManager manager) {
		if (waypoint == null) {
			return "";
		}
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			String name = trimmedName(waypoint);
			return name.isEmpty() ? "Group" : name;
		}
		if (waypoint.getType() == Waypoint.Type.FOLDER) {
			String name = trimmedName(waypoint);
			return name.isEmpty() ? "Folder" : name;
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP && manager != null) {
			return manager.getClumpDisplayName(waypoint);
		}

		String coords = waypoint.getX() + ", " + (waypoint.isDynamicY() ? waypoint.getDynamicYLabel() : Integer.toString(waypoint.getY())) + ", " + waypoint.getZ();
		String name = trimmedName(waypoint);
		return name.isEmpty() ? "(" + coords + ")" : name + " (" + coords + ")";
	}

	static int groupMemberCount(String groupId, WaypointManager manager) {
		if (groupId == null || manager == null) {
			return 0;
		}
		GroupData data = manager.getGroupData(groupId);
		if (data == null) {
			return 0;
		}
		int count = 0;
		for (String memberId : data.getMemberIds()) {
			if (memberId != null && manager.getById(memberId) != null) {
				count++;
			}
		}
		return count;
	}

	static double[] groupAverage(String groupId, WaypointManager manager) {
		if (groupId == null || groupId.isBlank() || manager == null) {
			return null;
		}
		List<Waypoint> members = manager.getGroupMembers(groupId);
		if (members == null || members.isEmpty()) {
			return null;
		}
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int maxY = Integer.MIN_VALUE;
		int maxZ = Integer.MIN_VALUE;
		boolean any = false;
		for (Waypoint wp : members) {
			if (wp == null || wp.getType() == Waypoint.Type.GROUP) {
				continue;
			}
			BlockPos p = wp.getPosition();
			minX = Math.min(minX, p.getX());
			minY = Math.min(minY, p.getY());
			minZ = Math.min(minZ, p.getZ());
			maxX = Math.max(maxX, p.getX());
			maxY = Math.max(maxY, p.getY());
			maxZ = Math.max(maxZ, p.getZ());
			any = true;
		}
		if (!any) {
			return null;
		}
		return new double[] {
			(minX + maxX) / 2.0,
			(minY + maxY) / 2.0,
			(minZ + maxZ) / 2.0
		};
	}

	static String ellipsize(Font font, String text, int maxWidthPx) {
		if (text == null || maxWidthPx <= 0) {
			return "";
		}
		if (font == null || font.width(text) <= maxWidthPx) {
			return text;
		}
		String ellipsis = "...";
		int ellipsisWidth = font.width(ellipsis);
		if (ellipsisWidth >= maxWidthPx) {
			return font.plainSubstrByWidth(text, maxWidthPx);
		}
		String base = font.plainSubstrByWidth(text, Math.max(0, maxWidthPx - ellipsisWidth));
		return base == null || base.isEmpty() ? ellipsis : base + ellipsis;
	}

	private static String trimmedName(Waypoint waypoint) {
		String name = waypoint.getName();
		return name != null ? name.trim() : "";
	}
}
