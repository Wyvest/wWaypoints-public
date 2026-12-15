package com.wwaypoints.client;

import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Captures live model shapes and retains their last non-air/stored fallback. */
final class BlockModelHighlightShapeCache {
	private static final Map<BlockPos, VoxelShape> LAST_NON_AIR_SHAPES = new HashMap<>();
	private static Level cachedLevel;

	private BlockModelHighlightShapeCache() {
	}

	static void releaseWorld() {
		cachedLevel = null;
		LAST_NON_AIR_SHAPES.clear();
	}

	static void clear() {
		releaseWorld();
		clearStoredShapeData();
	}

	static void refresh(BlockPos pos, BlockModelShape fallbackShape) {
		if (pos == null || !ensureCurrentLevel()) return;
		LAST_NON_AIR_SHAPES.remove(pos.immutable());
		VoxelShape shape = currentNonAirShape(pos);
		if (shape != null && !shape.isEmpty()) {
			setStoredShapeData(pos, BlockModelShape.fromVoxelShape(shape));
			LAST_NON_AIR_SHAPES.put(pos.immutable(), shape);
		} else {
			setStoredShapeData(pos, fallbackShape);
		}
	}

	static BlockModelShape captureCurrent(BlockPos pos) {
		if (pos == null || !ensureCurrentLevel()) return null;
		return BlockModelShape.fromVoxelShape(currentNonAirShape(pos));
	}

	static BlockModelShape captureCurrentOrStored(BlockPos pos, BlockModelShape stored) {
		BlockModelShape current = captureCurrent(pos);
		return current != null ? current : BlockModelShape.copy(stored);
	}

	static VoxelShape shape(BlockPos pos) {
		if (pos == null || !ensureCurrentLevel()) return null;
		BlockState state = blockState(pos);
		if (state == null || state.isAir()) {
			BlockModelShape stored = storedShapeData(pos);
			if (stored != null) {
				VoxelShape storedShape = BlockModelRenderPass.restore(stored);
				if (storedShape != null && !storedShape.isEmpty()) {
					LAST_NON_AIR_SHAPES.put(pos.immutable(), storedShape);
					return storedShape;
				}
			}
			return LAST_NON_AIR_SHAPES.get(pos.immutable());
		}
		VoxelShape shape = nonAirShape(pos, state);
		if (shape != null && !shape.isEmpty()) {
			setStoredShapeData(pos, BlockModelRenderPass.capture(shape));
			LAST_NON_AIR_SHAPES.put(pos.immutable(), shape);
		}
		return shape;
	}

	static boolean isFullCube(BlockPos pos) {
		VoxelShape shape = shape(pos);
		if (shape == null || shape.isEmpty()) return false;
		List<AABB> boxes = BlockModelRenderPass.boxes(shape);
		if (boxes.size() != 1) return false;
		AABB box = boxes.get(0);
		return nearly(box.minX, 0.0) && nearly(box.minY, 0.0) && nearly(box.minZ, 0.0)
			&& nearly(box.maxX, 1.0) && nearly(box.maxY, 1.0) && nearly(box.maxZ, 1.0);
	}

	static boolean allFullCube(Set<BlockPos> positions) {
		if (positions == null || positions.isEmpty()) return false;
		for (BlockPos pos : positions) if (!isFullCube(pos)) return false;
		return true;
	}

	static boolean containsPoint(BlockPos pos, Vec3 worldPoint, double expand) {
		return containsPoint(shape(pos), pos, worldPoint, expand);
	}

	static boolean containsPoint(Set<BlockPos> positions, Vec3 worldPoint, double expand) {
		if (positions == null || worldPoint == null) return false;
		for (BlockPos pos : positions) if (containsPoint(pos, worldPoint, expand)) return true;
		return false;
	}

	static boolean containsPointOrFallback(BlockPos pos, Vec3 worldPoint, double expand) {
		VoxelShape shape = shape(pos);
		if (shape == null || shape.isEmpty()) return containsExpandedBlock(pos, worldPoint, expand);
		return containsPoint(shape, pos, worldPoint, expand);
	}

	private static boolean containsPoint(VoxelShape shape, BlockPos pos, Vec3 worldPoint, double expand) {
		if (shape == null || shape.isEmpty() || pos == null || worldPoint == null) return false;
		double localX = worldPoint.x - pos.getX();
		double localY = worldPoint.y - pos.getY();
		double localZ = worldPoint.z - pos.getZ();
		for (AABB box : BlockModelRenderPass.boxes(shape)) {
			if (localX >= box.minX - expand && localX <= box.maxX + expand
				&& localY >= box.minY - expand && localY <= box.maxY + expand
				&& localZ >= box.minZ - expand && localZ <= box.maxZ + expand) return true;
		}
		return false;
	}

	private static boolean containsExpandedBlock(BlockPos pos, Vec3 point, double expand) {
		return pos != null && point != null
			&& point.x >= pos.getX() - expand && point.x <= pos.getX() + 1.0 + expand
			&& point.y >= pos.getY() - expand && point.y <= pos.getY() + 1.0 + expand
			&& point.z >= pos.getZ() - expand && point.z <= pos.getZ() + 1.0 + expand;
	}

	private static boolean ensureCurrentLevel() {
		Minecraft minecraft = Minecraft.getInstance();
		Level level = minecraft != null ? minecraft.level : null;
		if (cachedLevel != level) {
			cachedLevel = level;
			LAST_NON_AIR_SHAPES.clear();
		}
		return level != null;
	}

	private static VoxelShape currentNonAirShape(BlockPos pos) {
		BlockState state = blockState(pos);
		return state == null || state.isAir() ? null : nonAirShape(pos, state);
	}

	private static VoxelShape nonAirShape(BlockPos pos, BlockState state) {
		VoxelShape shape = state.getShape(cachedLevel, pos, CollisionContext.empty());
		if (shape == null || shape.isEmpty()) shape = state.getCollisionShape(cachedLevel, pos, CollisionContext.empty());
		return shape;
	}

	private static BlockModelShape storedShapeData(BlockPos pos) {
		WaypointManager manager = waypointManager();
		if (manager == null || pos == null) return null;
		Waypoint waypoint = BlockModelRenderPass.ownerAt(manager, pos);
		if (waypoint == null) return null;
		if (waypoint.getType() == Waypoint.Type.NORMAL) return waypoint.getBlockModelShape();
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			ClumpData clump = manager.getClumpData(waypoint.getId());
			ClumpData.Member member = clump != null ? clump.getMembersByPos().get(pos) : null;
			return member != null ? member.blockModelShape() : null;
		}
		return null;
	}

	private static void setStoredShapeData(BlockPos pos, BlockModelShape shape) {
		WaypointManager manager = waypointManager();
		if (manager == null || pos == null) return;
		Waypoint waypoint = BlockModelRenderPass.ownerAt(manager, pos);
		if (waypoint == null) return;
		if (waypoint.getType() == Waypoint.Type.NORMAL) {
			if (!sameShape(waypoint.getBlockModelShape(), shape)) waypoint.setBlockModelShape(shape);
		} else if (waypoint.getType() == Waypoint.Type.CLUMP) {
			ClumpData clump = manager.getClumpData(waypoint.getId());
			ClumpData.Member member = clump != null ? clump.getMembersByPos().get(pos) : null;
			if (member != null && !sameShape(member.blockModelShape(), shape)) clump.putMember(member.withBlockModelShape(shape));
		}
	}

	private static void clearStoredShapeData() {
		WaypointManager manager = waypointManager();
		if (manager == null) return;
		for (Waypoint waypoint : manager.getInternal()) {
			if (waypoint == null) continue;
			waypoint.clearBlockModelShape();
			if (waypoint.getType() != Waypoint.Type.CLUMP) continue;
			ClumpData clump = manager.getClumpData(waypoint.getId());
			if (clump == null) continue;
			for (ClumpData.Member member : new ArrayList<>(clump.getMembersByPos().values())) {
				if (member != null) clump.putMember(member.withBlockModelShape(null));
			}
		}
	}

	private static WaypointManager waypointManager() {
		try { return WaypointsClient.waypointManager; } catch (Throwable ignored) { return null; }
	}

	static BlockState blockState(BlockPos pos) {
		Minecraft minecraft = Minecraft.getInstance();
		Level level = minecraft != null ? minecraft.level : null;
		return level == null || pos == null ? null : level.getBlockState(pos);
	}

	private static boolean sameShape(BlockModelShape first, BlockModelShape second) {
		return first == null ? second == null : first.sameAs(second);
	}

	private static boolean nearly(double first, double second) {
		return Math.abs(first - second) <= 0.000001;
	}
}
