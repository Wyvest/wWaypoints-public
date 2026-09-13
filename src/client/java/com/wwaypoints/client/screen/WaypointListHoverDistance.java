package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointDimensionProjectionService;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

final class WaypointListHoverDistance {
	private WaypointListHoverDistance() {}

	static String label(WaypointListScreen screen, Waypoint waypoint, boolean hovered) {
		if (!hovered || screen.client().player == null) return "";
		return label(waypoint, WaypointsClient.waypointManager, screen.client().player.blockPosition(),
			WaypointsClient.getCurrentDimensionId(), WaypointsClient.getActiveDimensionId());
	}

	static String label(Waypoint waypoint, WaypointManager manager, BlockPos player,
		String playerDimension, String viewedDimension) {
		if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER || player == null
			|| playerDimension == null || viewedDimension == null) return "";
		if (!playerDimension.equals(viewedDimension)) {
			if (!WaypointDimensionProjectionService.canProject(playerDimension, viewedDimension)) return "";
			player = WaypointDimensionProjectionService.projectPosition(player, playerDimension, viewedDimension);
		}
		// Match the representative coordinates displayed by the list's details editor.
		double[] average = waypoint.getType() == Waypoint.Type.GROUP
			? WaypointListFormat.groupAverage(waypoint.getId(), manager)
			: waypoint.getType() == Waypoint.Type.CLUMP && manager != null ? manager.clumpAverage(waypoint.getId()) : null;
		Vec3 target = average == null ? Vec3.atLowerCornerOf(waypoint.getPosition())
			: new Vec3(average[0], average[1], average[2]);
		// Dynamic-Y labels measure horizontal distance, as in the world overlay.
		if (waypoint.getType() == Waypoint.Type.NORMAL && waypoint.isDynamicY()) {
			target = new Vec3(target.x, player.getY(), target.z);
		}
		int blocks = (int) Math.min(Integer.MAX_VALUE, Math.round(target.distanceTo(Vec3.atLowerCornerOf(player))));
		return waypoint.getDistanceLabel(blocks);
	}
}
