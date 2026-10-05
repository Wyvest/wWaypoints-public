package com.wwaypoints.client;

import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Aligns HUD labels with the same live/stored model geometry as world highlights. */
public final class WaypointLabelAnchor {
	private WaypointLabelAnchor() {}

	public static void modelBaseInto(WaypointManager manager, Waypoint waypoint, double[] out) {
		ClumpData clump = waypoint.getType() == Waypoint.Type.CLUMP ? manager.getClumpData(waypoint.getId()) : null;
		Iterable<BlockPos> positions = clump != null && clump.size() > 0
			? clump.getMembersByPos().keySet() : List.of(waypoint.getPosition());
		modelBaseInto(positions, WaypointLabelAnchor::localBounds, out);
	}

	private static AABB localBounds(BlockPos pos) {
		VoxelShape shape = BlockModelHighlightShapeCache.shape(pos);
		return shape != null && !shape.isEmpty() ? shape.bounds() : null;
	}

	static void modelBaseInto(Iterable<BlockPos> positions, Function<BlockPos, AABB> boundsFor, double[] out) {
		double minX = Double.POSITIVE_INFINITY;
		double minZ = Double.POSITIVE_INFINITY;
		double maxX = Double.NEGATIVE_INFINITY;
		double maxY = Double.NEGATIVE_INFINITY;
		double maxZ = Double.NEGATIVE_INFINITY;
		for (BlockPos pos : positions) {
			AABB bounds = boundsFor.apply(pos);
			// Missing models use the same unit-cube fallback as the highlight renderer.
			minX = Math.min(minX, pos.getX() + (bounds != null ? bounds.minX : 0.0));
			minZ = Math.min(minZ, pos.getZ() + (bounds != null ? bounds.minZ : 0.0));
			maxX = Math.max(maxX, pos.getX() + (bounds != null ? bounds.maxX : 1.0));
			maxY = Math.max(maxY, pos.getY() + (bounds != null ? bounds.maxY : 1.0));
			maxZ = Math.max(maxZ, pos.getZ() + (bounds != null ? bounds.maxZ : 1.0));
		}
		if (!Double.isFinite(maxY)) return;
		out[0] = (minX + maxX) * 0.5;
		// Offsets historically start at a unit cube's bottom. Retain that clearance above its top.
		out[1] = maxY - 1.0;
		out[2] = (minZ + maxZ) * 0.5;
	}
}
