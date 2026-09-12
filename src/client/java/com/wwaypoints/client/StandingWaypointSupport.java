package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Resolves physical support, including non-colliding floor controls at the player's feet. */
final class StandingWaypointSupport {
	private static final double EPSILON = 1.0e-5;

	private StandingWaypointSupport() {}

	static BlockPos resolve(Player player) {
		AABB feet = player.getBoundingBox();
		double y = player.getY();
		BlockPos best = null;
		double bestDistance = Double.POSITIVE_INFINITY;
		boolean bestControl = false;
		CollisionContext context = CollisionContext.of(player);
		// Two cells below include tall collision shapes such as fences and walls.
		for (int by = Mth.floor(y); by >= Mth.floor(y) - 2; by--) {
			for (int bx = Mth.floor(feet.minX + EPSILON); bx <= Mth.floor(feet.maxX - EPSILON); bx++) {
				for (int bz = Mth.floor(feet.minZ + EPSILON); bz <= Mth.floor(feet.maxZ - EPSILON); bz++) {
					BlockPos pos = new BlockPos(bx, by, bz);
					BlockState state = player.level().getBlockState(pos);
					if (state.isAir() || WaypointTargetingService.isFoliageBlock(player.level(), pos)) continue;
					boolean control = isFloorControl(state) && Math.abs(y - by) <= EPSILON;
					var shape = control ? state.getShape(player.level(), pos, context)
						: state.getCollisionShape(player.level(), pos, context);
					for (AABB local : shape.toAabbs()) {
						AABB box = local.move(bx, by, bz);
						if (!touchesFeet(feet, y, pos, box, control)) continue;
						double distance = horizontalDistanceSquared(player.getX(), player.getZ(), box);
						if (best == null || (control && !bestControl)
							|| (control == bestControl && distance < bestDistance)) {
							best = pos;
							bestDistance = distance;
							bestControl = control;
						}
					}
				}
			}
		}
		return best;
	}

	static boolean isFloorControl(BlockState state) {
		// One snow layer has an outline but no collision, just like a pressure plate.
		return (state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1)
			|| state.getBlock() instanceof BasePressurePlateBlock
			|| (state.getBlock() instanceof FaceAttachedHorizontalDirectionalBlock
				&& state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == AttachFace.FLOOR);
	}

	static boolean touchesFeet(AABB feet, double y, BlockPos pos, AABB box, boolean floorControl) {
		// Keep placement in the player's coordinate column. Sneaking to an edge must
		// still allow the old air/button placement instead of snapping to nearby support.
		if (pos.getX() != Mth.floor((feet.minX + feet.maxX) * 0.5)
			|| pos.getZ() != Mth.floor((feet.minZ + feet.maxZ) * 0.5)) return false;
		if (box.maxX <= feet.minX + EPSILON || box.minX >= feet.maxX - EPSILON
			|| box.maxZ <= feet.minZ + EPSILON || box.minZ >= feet.maxZ - EPSILON) return false;
		return floorControl ? box.minY <= y + EPSILON && box.maxY >= y - EPSILON
			: Math.abs(box.maxY - y) <= EPSILON;
	}

	private static double horizontalDistanceSquared(double x, double z, AABB box) {
		double dx = Math.max(box.minX - x, Math.max(0, x - box.maxX));
		double dz = Math.max(box.minZ - z, Math.max(0, z - box.maxZ));
		return dx * dx + dz * dz;
	}
}
