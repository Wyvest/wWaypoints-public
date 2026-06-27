package com.wwaypoints.client;

import net.minecraft.core.BlockPos;

public final class WaypointConnectionLimit {
	public static final long MAX_CONNECTED_WAYPOINTS = 10_000L;

	private WaypointConnectionLimit() {
	}

	public static boolean withinLimit(BlockPos a, BlockPos b) {
		return connectedWaypointCount(a, b) <= MAX_CONNECTED_WAYPOINTS;
	}

	public static long connectedWaypointCount(BlockPos a, BlockPos b) {
		if (a == null || b == null) {
			return Long.MAX_VALUE;
		}
		long xSize = axisSize(a.getX(), b.getX());
		long ySize = axisSize(a.getY(), b.getY());
		long zSize = axisSize(a.getZ(), b.getZ());
		long xySize = saturatedMultiply(xSize, ySize);
		return saturatedMultiply(xySize, zSize);
	}

	private static long axisSize(int a, int b) {
		return Math.abs((long) a - (long) b) + 1L;
	}

	private static long saturatedMultiply(long a, long b) {
		if (a != 0L && b > Long.MAX_VALUE / a) {
			return Long.MAX_VALUE;
		}
		return a * b;
	}
}
