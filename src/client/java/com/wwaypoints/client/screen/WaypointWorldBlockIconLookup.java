package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;

import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

final class WaypointWorldBlockIconLookup {
	private WaypointWorldBlockIconLookup() {
	}

	static String currentWorldBlockIconId(
		Waypoint waypoint,
		boolean createDraftActive,
		Supplier<BlockPos> draftPosition,
		Function<BlockPos, String> worldBlockIcon,
		Function<BlockPos, String> worldBlockIconIgnoringAir
	) {
		if (waypoint != null && waypoint.getType() == Waypoint.Type.CLUMP) {
			String majority = majorityClumpBlockIconId(waypoint, worldBlockIconIgnoringAir);
			if (majority != null && !majority.isBlank()) {
				return majority;
			}
		}
		if (waypoint != null && waypoint.getPosition() != null) {
			return worldBlockIcon.apply(waypoint.getPosition());
		}
		if (createDraftActive) {
			BlockPos pos = draftPosition.get();
			if (pos != null) {
				return worldBlockIcon.apply(pos);
			}
		}
		return null;
	}

	static String majorityClumpBlockIconId(Waypoint waypoint, Function<BlockPos, String> worldBlockIconIgnoringAir) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.CLUMP || WaypointsClient.waypointManager == null) {
			return null;
		}
		ClumpData data = WaypointsClient.waypointManager.getClumpData(waypoint.getId());
		if (data == null || data.getMembersByPos().isEmpty()) {
			return null;
		}
		return ClumpBlockIconService.majorityIconId(
			data.getMembersByPos().values(),
			worldBlockIconIgnoringAir
		);
	}

	static ClumpIconChoice mostCommonBlockIconForClump(
		String clumpId,
		String currentIconId,
		String defaultIconId,
		Minecraft minecraft,
		Function<BlockPos, String> worldBlockIconIgnoringAir,
		IntUnaryOperator randomIndex
	) {
		if (clumpId == null || minecraft == null || minecraft.level == null) {
			return null;
		}
		ClumpData data = WaypointsClient.waypointManager.getClumpData(clumpId);
		if (data == null || data.size() <= 0) {
			return null;
		}
		return ClumpBlockIconService.mostCommonIcon(
			data.getMembersByPos().values(),
			currentIconId,
			worldBlockIconIgnoringAir,
			defaultIconId,
			randomIndex
		);
	}
}







