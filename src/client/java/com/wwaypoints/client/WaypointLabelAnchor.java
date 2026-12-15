package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Aligns HUD labels with the same live/stored model geometry as world highlights. */
public final class WaypointLabelAnchor {
	private static final AABB UNIT_CUBE = new AABB(0, 0, 0, 1, 1, 1);

	private WaypointLabelAnchor() {}

	public static double heightOffset(ModConfig cfg, Waypoint wp) {
		if (cfg == null) {
			return 0.0;
		}
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
		if (globals != null && Float.isFinite(globals.labelEyeOffset)) {
			return globals.labelEyeOffset;
		}
		return cfg.labelEyeOffset;
	}


	public static void baseInto(WaypointManager manager, Waypoint wp, double[] out3) {
		if (out3 == null || out3.length < 3 || manager == null || wp == null) return;
		if (wp.getType() == Waypoint.Type.CLUMP && manager.clumpAverageInto(wp.getId(), out3)) {
			out3[0] = out3[0] + 0.5;
			out3[2] = out3[2] + 0.5;
			return;
		}
		BlockPos p = wp.getPosition();
		out3[0] = p.getX() + 0.5;
		out3[1] = p.getY();
		out3[2] = p.getZ() + 0.5;
	}


	public static double dynamicY(Waypoint waypoint, double playerEyeY) {
		double offset = waypoint != null ? waypoint.getDynamicYOffset() : 0.0;
		double y = playerEyeY + offset;
		return Double.isFinite(y) ? y : playerEyeY;
	}

	public static void modelBaseInto(WaypointManager manager, Waypoint waypoint, double[] out) {
		ClumpData clump = waypoint.getType() == Waypoint.Type.CLUMP ? manager.getClumpData(waypoint.getId()) : null;
		if (clump != null && clump.size() > 0) {
			modelBaseInto(clump.getMembersByPos().keySet(), WaypointLabelAnchor::localBounds, out);
			return;
		}
		BlockPos pos = waypoint.getPosition();
		AABB bounds = localBounds(pos);
		if (bounds == null) bounds = UNIT_CUBE;
		setAnchor(pos.getX() + bounds.minX, pos.getX() + bounds.maxX, pos.getY() + bounds.maxY,
			pos.getZ() + bounds.minZ, pos.getZ() + bounds.maxZ, out);
	}

	private static AABB localBounds(BlockPos pos) {
		VoxelShape shape = BlockModelHighlightShapeCache.shape(pos);
		return shape != null && !shape.isEmpty() ? BlockModelRenderPass.bounds(shape) : null;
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
		setAnchor(minX, maxX, maxY, minZ, maxZ, out);
	}

	private static void setAnchor(double minX, double maxX, double maxY, double minZ, double maxZ, double[] out) {
		if (!Double.isFinite(maxY)) return;
		out[0] = (minX + maxX) * 0.5;
		// Offsets historically start at a unit cube's bottom. Retain that clearance above its top.
		out[1] = maxY - 1.0;
		out[2] = (minZ + maxZ) * 0.5;
	}
}
