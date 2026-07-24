package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wwaypoints.WaypointsClient;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BlockModelHighlightGeometry {
	private static final double EXPAND = 0.002;
	private static final Map<BlockPos, VoxelShape> LAST_NON_AIR_SHAPES = new HashMap<>();
	private static Level cachedLevel;

	private BlockModelHighlightGeometry() {
	}

	static boolean renderFill(PoseStack matrices, VertexConsumer consumer, BlockPos pos, Vec3 cameraPos, int rgb, int fillAlpha) {
		return renderFill(matrices, consumer, pos, cameraPos, rgb, fillAlpha, null);
	}

	static boolean renderClumpFill(PoseStack matrices, VertexConsumer consumer, Set<BlockPos> positions, Vec3 cameraPos, int rgb, int fillAlpha) {
		return renderClumpFill(matrices, consumer, positions, positions, cameraPos, rgb, fillAlpha);
	}

	static boolean renderClumpFill(PoseStack matrices, VertexConsumer consumer, Set<BlockPos> renderPositions, Set<BlockPos> clumpPositions, Vec3 cameraPos, int rgb, int fillAlpha) {
		if (renderPositions == null || renderPositions.isEmpty()) {
			return false;
		}
		boolean drew = false;
		for (BlockPos pos : renderPositions) {
			drew |= renderFill(matrices, consumer, pos, cameraPos, rgb, fillAlpha, clumpPositions);
		}
		return drew;
	}

	private static boolean renderFill(PoseStack matrices, VertexConsumer consumer, BlockPos pos, Vec3 cameraPos, int rgb, int fillAlpha, Set<BlockPos> clumpPositions) {
		if (fillAlpha <= 0) {
			return true;
		}
		VoxelShape shape = blockModelShape(pos);
		if (shape == null || shape.isEmpty()) {
			return false;
		}
		List<AABB> boxes = shape.toAabbs();
		if (boxes.isEmpty()) {
			return false;
		}
		List<Double> xs = shapeCoords(boxes, Axis.X);
		List<Double> ys = shapeCoords(boxes, Axis.Y);
		List<Double> zs = shapeCoords(boxes, Axis.Z);
		boolean[][][] occupied = occupancy(boxes, xs, ys, zs);
		PoseStack.Pose pose = matrices.last();
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		for (int x = 0; x < xs.size() - 1; x++) {
			for (int y = 0; y < ys.size() - 1; y++) {
				for (int z = 0; z < zs.size() - 1; z++) {
					if (!occupied[x][y][z]) {
						continue;
					}
					drawExposedCellFaces(pose, consumer, pos, cameraPos, clumpPositions, occupied, xs, ys, zs, x, y, z, r, g, b, fillAlpha);
				}
			}
		}
		return true;
	}

	static boolean renderOutline(PoseStack matrices, VertexConsumer consumer, BlockPos pos, Vec3 cameraPos, int rgb, int alpha, float lineWidth) {
		return renderOutline(matrices, consumer, pos, cameraPos, rgb, alpha, lineWidth, null);
	}

	static boolean renderClumpOutline(PoseStack matrices, VertexConsumer consumer, Set<BlockPos> positions, Vec3 cameraPos, int rgb, int alpha, float lineWidth) {
		return renderClumpOutline(matrices, consumer, positions, positions, cameraPos, rgb, alpha, lineWidth);
	}

	static boolean renderClumpOutline(PoseStack matrices, VertexConsumer consumer, Set<BlockPos> renderPositions, Set<BlockPos> clumpPositions, Vec3 cameraPos, int rgb, int alpha, float lineWidth) {
		if (renderPositions == null || renderPositions.isEmpty()) {
			return false;
		}
		boolean drew = false;
		for (BlockPos pos : renderPositions) {
			drew |= renderOutline(matrices, consumer, pos, cameraPos, rgb, alpha, lineWidth, clumpPositions);
		}
		return drew;
	}

	static boolean hasModelShape(BlockPos pos) {
		VoxelShape shape = blockModelShape(pos);
		return shape != null && !shape.isEmpty();
	}

	static boolean isFullCubeShape(BlockPos pos) {
		return isFullCube(pos);
	}

	static boolean neighborCoversFullFace(BlockPos pos, Set<BlockPos> clumpPositions, Direction direction) {
		return neighborCoversFace(pos, clumpPositions, direction, 0.0, 0.0, 1.0, 1.0);
	}

	public static void clearLastAirShapeCache() {
		LAST_NON_AIR_SHAPES.clear();
		clearStoredShapeData();
	}

	static void refreshShapeCache(BlockPos pos) {
		refreshShapeCache(pos, null);
	}

	static void refreshShapeCache(BlockPos pos, BlockModelShape fallbackShape) {
		if (pos == null || !ensureCurrentLevel()) {
			return;
		}
		LAST_NON_AIR_SHAPES.remove(pos.immutable());
		VoxelShape shape = currentNonAirShape(pos);
		if (shape != null && !shape.isEmpty()) {
			BlockModelShape data = BlockModelShape.fromVoxelShape(shape);
			setStoredShapeData(pos, data);
			LAST_NON_AIR_SHAPES.put(pos.immutable(), shape);
		} else {
			setStoredShapeData(pos, fallbackShape);
		}
	}

	public static BlockModelShape captureCurrentShapeData(BlockPos pos) {
		if (pos == null || !ensureCurrentLevel()) {
			return null;
		}
		return BlockModelShape.fromVoxelShape(currentNonAirShape(pos));
	}

	static BlockModelShape captureCurrentOrStoredShapeData(BlockPos pos, BlockModelShape stored) {
		BlockModelShape current = captureCurrentShapeData(pos);
		return current != null ? current : BlockModelShape.copy(stored);
	}

	private static boolean renderOutline(PoseStack matrices, VertexConsumer consumer, BlockPos pos, Vec3 cameraPos, int rgb, int alpha, float lineWidth, Set<BlockPos> clumpPositions) {
		VoxelShape shape = blockModelShape(pos);
		if (shape == null || shape.isEmpty()) {
			return false;
		}
		List<AABB> boxes = shape.toAabbs();
		if (boxes.isEmpty()) {
			return false;
		}
		List<Double> xs = shapeCoords(boxes, Axis.X);
		List<Double> ys = shapeCoords(boxes, Axis.Y);
		List<Double> zs = shapeCoords(boxes, Axis.Z);
		boolean[][][] occupied = occupancy(boxes, xs, ys, zs);
		PoseStack.Pose pose = matrices.last();
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		Map<ModelEdgeKey, EnumSet<Direction>> edges = new HashMap<>();
		for (int x = 0; x < xs.size() - 1; x++) {
			for (int y = 0; y < ys.size() - 1; y++) {
				for (int z = 0; z < zs.size() - 1; z++) {
					if (!occupied[x][y][z]) {
						continue;
					}
					addExposedCellEdges(pos, clumpPositions, occupied, xs, ys, zs, x, y, z, edges);
				}
			}
		}
		boolean drew = false;
		for (Map.Entry<ModelEdgeKey, EnumSet<Direction>> entry : edges.entrySet()) {
			if (entry.getValue().size() < 2) {
				continue;
			}
			ModelPoint a = entry.getKey().a();
			ModelPoint c = entry.getKey().b();
			float ax = modelCoord(pos.getX(), a.x(), cameraPos.x);
			float ay = modelCoord(pos.getY(), a.y(), cameraPos.y);
			float az = modelCoord(pos.getZ(), a.z(), cameraPos.z);
			float bx = modelCoord(pos.getX(), c.x(), cameraPos.x);
			float by = modelCoord(pos.getY(), c.y(), cameraPos.y);
			float bz = modelCoord(pos.getZ(), c.z(), cameraPos.z);
			WaypointWorldRenderer.line(pose, consumer, ax, ay, az, bx, by, bz, r, g, b, alpha, lineWidth);
			drew = true;
		}
		return drew;
	}

	private static boolean edgeOnSharedClumpFace(BlockPos pos, Set<BlockPos> clumpPositions, double x1, double y1, double z1, double x2, double y2, double z2) {
		if (pos == null || clumpPositions == null || clumpPositions.isEmpty()) {
			return false;
		}
		if (nearly(y1, 0.0) && nearly(y2, 0.0)) {
			return sameBlockClumpNeighbor(pos, pos.below(), clumpPositions)
				|| sameBlockNeighborCoversHorizontalEdge(pos, clumpPositions, Direction.DOWN, x1, z1, x2, z2)
				|| neighborCoversEdge(pos, clumpPositions, Direction.DOWN, x1, z1, x2, z2);
		}
		if (nearly(y1, 1.0) && nearly(y2, 1.0)) {
			return sameBlockClumpNeighbor(pos, pos.above(), clumpPositions)
				|| sameBlockNeighborCoversHorizontalEdge(pos, clumpPositions, Direction.UP, x1, z1, x2, z2)
				|| neighborCoversEdge(pos, clumpPositions, Direction.UP, x1, z1, x2, z2);
		}
		if (nearly(x1, 0.0) && nearly(x2, 0.0)) {
			return neighborCoversEdge(pos, clumpPositions, Direction.WEST, y1, z1, y2, z2);
		}
		if (nearly(x1, 1.0) && nearly(x2, 1.0)) {
			return neighborCoversEdge(pos, clumpPositions, Direction.EAST, y1, z1, y2, z2);
		}
		if (nearly(z1, 0.0) && nearly(z2, 0.0)) {
			return neighborCoversEdge(pos, clumpPositions, Direction.NORTH, x1, y1, x2, y2);
		}
		if (nearly(z1, 1.0) && nearly(z2, 1.0)) {
			return neighborCoversEdge(pos, clumpPositions, Direction.SOUTH, x1, y1, x2, y2);
		}
		return false;
	}

	private enum Axis {
		X,
		Y,
		Z
	}

	private static List<Double> shapeCoords(List<AABB> boxes, Axis axis) {
		List<Double> coords = new ArrayList<>();
		for (AABB box : boxes) {
			if (box == null) {
				continue;
			}
			switch (axis) {
				case X -> {
					addCoord(coords, box.minX);
					addCoord(coords, box.maxX);
				}
				case Y -> {
					addCoord(coords, box.minY);
					addCoord(coords, box.maxY);
				}
				case Z -> {
					addCoord(coords, box.minZ);
					addCoord(coords, box.maxZ);
				}
			}
		}
		coords.sort(Double::compare);
		return coords;
	}

	private static void addCoord(List<Double> coords, double coord) {
		for (double existing : coords) {
			if (nearly(existing, coord)) {
				return;
			}
		}
		coords.add(coord);
	}

	private static boolean[][][] occupancy(List<AABB> boxes, List<Double> xs, List<Double> ys, List<Double> zs) {
		boolean[][][] occupied = new boolean[xs.size() - 1][ys.size() - 1][zs.size() - 1];
		for (int x = 0; x < xs.size() - 1; x++) {
			double cx = midpoint(xs.get(x), xs.get(x + 1));
			for (int y = 0; y < ys.size() - 1; y++) {
				double cy = midpoint(ys.get(y), ys.get(y + 1));
				for (int z = 0; z < zs.size() - 1; z++) {
					double cz = midpoint(zs.get(z), zs.get(z + 1));
					occupied[x][y][z] = contains(boxes, cx, cy, cz);
				}
			}
		}
		return occupied;
	}

	private static double midpoint(double a, double b) {
		return a + (b - a) * 0.5;
	}

	private static boolean contains(List<AABB> boxes, double x, double y, double z) {
		for (AABB box : boxes) {
			if (box != null
				&& x > box.minX && x < box.maxX
				&& y > box.minY && y < box.maxY
				&& z > box.minZ && z < box.maxZ) {
				return true;
			}
		}
		return false;
	}

	private static void drawExposedCellFaces(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		BlockPos pos,
		Vec3 cameraPos,
		Set<BlockPos> clumpPositions,
		boolean[][][] occupied,
		List<Double> xs,
		List<Double> ys,
		List<Double> zs,
		int x,
		int y,
		int z,
		int r,
		int g,
		int b,
		int alpha
	) {
		double x0 = xs.get(x);
		double x1 = xs.get(x + 1);
		double y0 = ys.get(y);
		double y1 = ys.get(y + 1);
		double z0 = zs.get(z);
		double z1 = zs.get(z + 1);
		if (empty(occupied, x, y, z - 1) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.NORTH, z0, x0, y0, x1, y1)) {
			quad(pose, consumer, Direction.NORTH, pos, cameraPos, x0, y0, z0, x1, y1, z0, r, g, b, alpha);
		}
		if (empty(occupied, x, y, z + 1) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.SOUTH, z1, x0, y0, x1, y1)) {
			quad(pose, consumer, Direction.SOUTH, pos, cameraPos, x0, y0, z1, x1, y1, z1, r, g, b, alpha);
		}
		if (empty(occupied, x - 1, y, z) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.WEST, x0, z0, y0, z1, y1)) {
			quad(pose, consumer, Direction.WEST, pos, cameraPos, x0, y0, z0, x0, y1, z1, r, g, b, alpha);
		}
		if (empty(occupied, x + 1, y, z) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.EAST, x1, z0, y0, z1, y1)) {
			quad(pose, consumer, Direction.EAST, pos, cameraPos, x1, y0, z0, x1, y1, z1, r, g, b, alpha);
		}
		if (empty(occupied, x, y - 1, z) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.DOWN, y0, x0, z0, x1, z1)) {
			quad(pose, consumer, Direction.DOWN, pos, cameraPos, x0, y0, z0, x1, y0, z1, r, g, b, alpha);
		}
		if (empty(occupied, x, y + 1, z) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.UP, y1, x0, z0, x1, z1)) {
			quad(pose, consumer, Direction.UP, pos, cameraPos, x0, y1, z0, x1, y1, z1, r, g, b, alpha);
		}
	}

	private static void addExposedCellEdges(
		BlockPos pos,
		Set<BlockPos> clumpPositions,
		boolean[][][] occupied,
		List<Double> xs,
		List<Double> ys,
		List<Double> zs,
		int x,
		int y,
		int z,
		Map<ModelEdgeKey, EnumSet<Direction>> edges
	) {
		double x0 = xs.get(x);
		double x1 = xs.get(x + 1);
		double y0 = ys.get(y);
		double y1 = ys.get(y + 1);
		double z0 = zs.get(z);
		double z1 = zs.get(z + 1);
		if (empty(occupied, x, y, z - 1) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.NORTH, z0, x0, y0, x1, y1)) {
			addFaceEdges(edges, Direction.NORTH, x0, y0, z0, x1, y1, z0);
		}
		if (empty(occupied, x, y, z + 1) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.SOUTH, z1, x0, y0, x1, y1)) {
			addFaceEdges(edges, Direction.SOUTH, x0, y0, z1, x1, y1, z1);
		}
		if (empty(occupied, x - 1, y, z) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.WEST, x0, z0, y0, z1, y1)) {
			addFaceEdges(edges, Direction.WEST, x0, y0, z0, x0, y1, z1);
		}
		if (empty(occupied, x + 1, y, z) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.EAST, x1, z0, y0, z1, y1)) {
			addFaceEdges(edges, Direction.EAST, x1, y0, z0, x1, y1, z1);
		}
		if (empty(occupied, x, y - 1, z) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.DOWN, y0, x0, z0, x1, z1)) {
			addFaceEdges(edges, Direction.DOWN, x0, y0, z0, x1, y0, z1);
		}
		if (empty(occupied, x, y + 1, z) && !faceOnSharedClumpFace(pos, clumpPositions, Direction.UP, y1, x0, z0, x1, z1)) {
			addFaceEdges(edges, Direction.UP, x0, y1, z0, x1, y1, z1);
		}
	}

	private static void addFaceEdges(Map<ModelEdgeKey, EnumSet<Direction>> edges, Direction direction, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		switch (direction) {
			case NORTH, SOUTH -> {
				addEdge(edges, new ModelPoint(minX, minY, minZ), new ModelPoint(maxX, minY, minZ), direction);
				addEdge(edges, new ModelPoint(maxX, minY, minZ), new ModelPoint(maxX, maxY, minZ), direction);
				addEdge(edges, new ModelPoint(maxX, maxY, minZ), new ModelPoint(minX, maxY, minZ), direction);
				addEdge(edges, new ModelPoint(minX, maxY, minZ), new ModelPoint(minX, minY, minZ), direction);
			}
			case WEST, EAST -> {
				addEdge(edges, new ModelPoint(minX, minY, minZ), new ModelPoint(minX, maxY, minZ), direction);
				addEdge(edges, new ModelPoint(minX, maxY, minZ), new ModelPoint(minX, maxY, maxZ), direction);
				addEdge(edges, new ModelPoint(minX, maxY, maxZ), new ModelPoint(minX, minY, maxZ), direction);
				addEdge(edges, new ModelPoint(minX, minY, maxZ), new ModelPoint(minX, minY, minZ), direction);
			}
			case DOWN, UP -> {
				addEdge(edges, new ModelPoint(minX, minY, minZ), new ModelPoint(maxX, minY, minZ), direction);
				addEdge(edges, new ModelPoint(maxX, minY, minZ), new ModelPoint(maxX, minY, maxZ), direction);
				addEdge(edges, new ModelPoint(maxX, minY, maxZ), new ModelPoint(minX, minY, maxZ), direction);
				addEdge(edges, new ModelPoint(minX, minY, maxZ), new ModelPoint(minX, minY, minZ), direction);
			}
		}
	}

	private static void addEdge(Map<ModelEdgeKey, EnumSet<Direction>> edges, ModelPoint a, ModelPoint b, Direction direction) {
		ModelEdgeKey key = compare(a, b) <= 0 ? new ModelEdgeKey(a, b) : new ModelEdgeKey(b, a);
		edges.computeIfAbsent(key, unused -> EnumSet.noneOf(Direction.class)).add(direction);
	}

	private static int compare(ModelPoint a, ModelPoint b) {
		int x = Double.compare(a.x(), b.x());
		if (x != 0) return x;
		int y = Double.compare(a.y(), b.y());
		if (y != 0) return y;
		return Double.compare(a.z(), b.z());
	}

	private record ModelPoint(double x, double y, double z) {}

	private record ModelEdgeKey(ModelPoint a, ModelPoint b) {}

	private static boolean empty(boolean[][][] occupied, int x, int y, int z) {
		return x < 0 || y < 0 || z < 0
			|| x >= occupied.length
			|| y >= occupied[x].length
			|| z >= occupied[x][y].length
			|| !occupied[x][y][z];
	}

	private static boolean faceOnSharedClumpFace(
		BlockPos pos,
		Set<BlockPos> clumpPositions,
		Direction direction,
		double plane,
		double minA,
		double minB,
		double maxA,
		double maxB
	) {
		if (pos == null || clumpPositions == null || clumpPositions.isEmpty()) {
			return false;
		}
		return switch (direction) {
			case WEST -> nearly(plane, 0.0) && neighborCoversFace(pos, clumpPositions, direction, minA, minB, maxA, maxB);
			case EAST -> nearly(plane, 1.0) && neighborCoversFace(pos, clumpPositions, direction, minA, minB, maxA, maxB);
			case DOWN -> nearly(plane, 0.0) && (sameBlockNeighborCoversHorizontalFace(pos, clumpPositions, direction, minA, minB, maxA, maxB)
				|| neighborCoversFace(pos, clumpPositions, direction, minA, minB, maxA, maxB));
			case UP -> nearly(plane, 1.0) && (sameBlockNeighborCoversHorizontalFace(pos, clumpPositions, direction, minA, minB, maxA, maxB)
				|| neighborCoversFace(pos, clumpPositions, direction, minA, minB, maxA, maxB));
			case NORTH -> nearly(plane, 0.0) && neighborCoversFace(pos, clumpPositions, direction, minA, minB, maxA, maxB);
			case SOUTH -> nearly(plane, 1.0) && neighborCoversFace(pos, clumpPositions, direction, minA, minB, maxA, maxB);
		};
	}

	private static boolean sameBlockNeighborCoversHorizontalFace(
		BlockPos pos,
		Set<BlockPos> clumpPositions,
		Direction direction,
		double minX,
		double minZ,
		double maxX,
		double maxZ
	) {
		BlockPos neighbor = pos.relative(direction);
		if (!sameBlockClumpNeighbor(pos, neighbor, clumpPositions)) {
			return false;
		}
		VoxelShape shape = blockModelShape(neighbor);
		return shape != null && !shape.isEmpty() && rectsCover(minX, minZ, maxX, maxZ, horizontalProjectionRects(shape.toAabbs()));
	}

	private static boolean sameBlockNeighborCoversHorizontalEdge(
		BlockPos pos,
		Set<BlockPos> clumpPositions,
		Direction direction,
		double x1,
		double z1,
		double x2,
		double z2
	) {
		BlockPos neighbor = pos.relative(direction);
		if (!sameBlockClumpNeighbor(pos, neighbor, clumpPositions)) {
			return false;
		}
		VoxelShape shape = blockModelShape(neighbor);
		return shape != null && !shape.isEmpty() && edgeCovered(x1, z1, x2, z2, horizontalProjectionRects(shape.toAabbs()));
	}

	private static boolean sameBlockClumpNeighbor(BlockPos pos, BlockPos neighbor, Set<BlockPos> clumpPositions) {
		if (pos == null || neighbor == null || clumpPositions == null || !clumpPositions.contains(neighbor)) {
			return false;
		}
		BlockState state = blockState(pos);
		BlockState neighborState = blockState(neighbor);
		return state != null && neighborState != null
			&& !state.isAir() && !neighborState.isAir()
			&& state.getBlock() == neighborState.getBlock();
	}

	private static boolean neighborCoversFace(
		BlockPos pos,
		Set<BlockPos> clumpPositions,
		Direction direction,
		double minA,
		double minB,
		double maxA,
		double maxB
	) {
		BlockPos neighbor = pos.relative(direction);
		if (!clumpPositions.contains(neighbor)) {
			return false;
		}
		VoxelShape shape = blockModelShape(neighbor);
		if (shape == null || shape.isEmpty()) {
			return false;
		}
		List<FaceRect> rects = boundaryRects(shape.toAabbs(), direction);
		return rectsCover(minA, minB, maxA, maxB, rects);
	}

	private static boolean neighborCoversEdge(
		BlockPos pos,
		Set<BlockPos> clumpPositions,
		Direction direction,
		double a1,
		double b1,
		double a2,
		double b2
	) {
		BlockPos neighbor = pos.relative(direction);
		if (!clumpPositions.contains(neighbor)) {
			return false;
		}
		VoxelShape shape = blockModelShape(neighbor);
		if (shape == null || shape.isEmpty()) {
			return false;
		}
		if (isFullCube(neighbor)) {
			return false;
		}
		return edgeCovered(a1, b1, a2, b2, boundaryRects(shape.toAabbs(), direction));
	}

	private record FaceRect(double minA, double minB, double maxA, double maxB) {}

	private static List<FaceRect> boundaryRects(List<AABB> boxes, Direction direction) {
		List<FaceRect> rects = new ArrayList<>();
		for (AABB box : boxes) {
			if (box == null) {
				continue;
			}
			switch (direction) {
				case WEST -> {
					if (nearly(box.maxX, 1.0)) rects.add(new FaceRect(box.minZ, box.minY, box.maxZ, box.maxY));
				}
				case EAST -> {
					if (nearly(box.minX, 0.0)) rects.add(new FaceRect(box.minZ, box.minY, box.maxZ, box.maxY));
				}
				case DOWN -> {
					if (nearly(box.maxY, 1.0)) rects.add(new FaceRect(box.minX, box.minZ, box.maxX, box.maxZ));
				}
				case UP -> {
					if (nearly(box.minY, 0.0)) rects.add(new FaceRect(box.minX, box.minZ, box.maxX, box.maxZ));
				}
				case NORTH -> {
					if (nearly(box.maxZ, 1.0)) rects.add(new FaceRect(box.minX, box.minY, box.maxX, box.maxY));
				}
				case SOUTH -> {
					if (nearly(box.minZ, 0.0)) rects.add(new FaceRect(box.minX, box.minY, box.maxX, box.maxY));
				}
			}
		}
		return rects;
	}

	private static List<FaceRect> horizontalProjectionRects(List<AABB> boxes) {
		List<FaceRect> rects = new ArrayList<>();
		for (AABB box : boxes) {
			if (box != null) {
				rects.add(new FaceRect(box.minX, box.minZ, box.maxX, box.maxZ));
			}
		}
		return rects;
	}

	private static boolean rectsCover(double minA, double minB, double maxA, double maxB, List<FaceRect> rects) {
		if (rects.isEmpty()) {
			return false;
		}
		List<Double> as = new ArrayList<>();
		List<Double> bs = new ArrayList<>();
		addCoord(as, minA);
		addCoord(as, maxA);
		addCoord(bs, minB);
		addCoord(bs, maxB);
		for (FaceRect rect : rects) {
			if (rect.maxA() <= minA || rect.minA() >= maxA || rect.maxB() <= minB || rect.minB() >= maxB) {
				continue;
			}
			addCoord(as, clamp(rect.minA(), minA, maxA));
			addCoord(as, clamp(rect.maxA(), minA, maxA));
			addCoord(bs, clamp(rect.minB(), minB, maxB));
			addCoord(bs, clamp(rect.maxB(), minB, maxB));
		}
		as.sort(Double::compare);
		bs.sort(Double::compare);
		for (int a = 0; a < as.size() - 1; a++) {
			double ca = midpoint(as.get(a), as.get(a + 1));
			for (int b = 0; b < bs.size() - 1; b++) {
				double cb = midpoint(bs.get(b), bs.get(b + 1));
				if (!pointCovered(ca, cb, rects)) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean edgeCovered(double a1, double b1, double a2, double b2, List<FaceRect> rects) {
		if (rects.isEmpty()) {
			return false;
		}
		if (nearly(a1, a2)) {
			return lineCovered(a1, Math.min(b1, b2), Math.max(b1, b2), false, rects);
		}
		if (nearly(b1, b2)) {
			return lineCovered(b1, Math.min(a1, a2), Math.max(a1, a2), true, rects);
		}
		return false;
	}

	private static boolean lineCovered(double constant, double min, double max, boolean alongA, List<FaceRect> rects) {
		List<Double> coords = new ArrayList<>();
		addCoord(coords, min);
		addCoord(coords, max);
		for (FaceRect rect : rects) {
			boolean crosses = alongA
				? constant >= rect.minB() && constant <= rect.maxB()
				: constant >= rect.minA() && constant <= rect.maxA();
			if (!crosses) {
				continue;
			}
			double rMin = alongA ? rect.minA() : rect.minB();
			double rMax = alongA ? rect.maxA() : rect.maxB();
			if (rMax <= min || rMin >= max) {
				continue;
			}
			addCoord(coords, clamp(rMin, min, max));
			addCoord(coords, clamp(rMax, min, max));
		}
		coords.sort(Double::compare);
		for (int i = 0; i < coords.size() - 1; i++) {
			double c = midpoint(coords.get(i), coords.get(i + 1));
			boolean covered = false;
			for (FaceRect rect : rects) {
				if (alongA) {
					covered = constant >= rect.minB() && constant <= rect.maxB() && c > rect.minA() && c < rect.maxA();
				} else {
					covered = constant >= rect.minA() && constant <= rect.maxA() && c > rect.minB() && c < rect.maxB();
				}
				if (covered) {
					break;
				}
			}
			if (!covered) {
				return false;
			}
		}
		return true;
	}

	private static boolean pointCovered(double a, double b, List<FaceRect> rects) {
		for (FaceRect rect : rects) {
			if (a > rect.minA() && a < rect.maxA() && b > rect.minB() && b < rect.maxB()) {
				return true;
			}
		}
		return false;
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	static boolean allFullCube(Set<BlockPos> positions) {
		if (positions == null || positions.isEmpty()) {
			return false;
		}
		for (BlockPos pos : positions) {
			if (!isFullCube(pos)) {
				return false;
			}
		}
		return true;
	}

	static boolean containsPoint(BlockPos pos, Vec3 worldPoint, double expand) {
		return containsPoint(blockModelShape(pos), pos, worldPoint, expand);
	}

	static boolean containsPoint(Set<BlockPos> positions, Vec3 worldPoint, double expand) {
		if (positions == null || worldPoint == null) {
			return false;
		}
		for (BlockPos pos : positions) {
			if (containsPoint(pos, worldPoint, expand)) {
				return true;
			}
		}
		return false;
	}

	static boolean containsPointOrFallback(BlockPos pos, Vec3 worldPoint, double expand) {
		VoxelShape shape = blockModelShape(pos);
		if (shape == null || shape.isEmpty()) {
			return containsExpandedBlock(pos, worldPoint, expand);
		}
		return containsPoint(shape, pos, worldPoint, expand);
	}

	private static boolean containsPoint(VoxelShape shape, BlockPos pos, Vec3 worldPoint, double expand) {
		if (shape == null || shape.isEmpty() || pos == null || worldPoint == null) {
			return false;
		}
		double localX = worldPoint.x - pos.getX();
		double localY = worldPoint.y - pos.getY();
		double localZ = worldPoint.z - pos.getZ();
		for (AABB box : shape.toAabbs()) {
			if (localX >= box.minX - expand && localX <= box.maxX + expand
				&& localY >= box.minY - expand && localY <= box.maxY + expand
				&& localZ >= box.minZ - expand && localZ <= box.maxZ + expand) {
				return true;
			}
		}
		return false;
	}

	private static boolean containsExpandedBlock(BlockPos pos, Vec3 worldPoint, double expand) {
		return pos != null && worldPoint != null
			&& worldPoint.x >= pos.getX() - expand && worldPoint.x <= pos.getX() + 1.0 + expand
			&& worldPoint.y >= pos.getY() - expand && worldPoint.y <= pos.getY() + 1.0 + expand
			&& worldPoint.z >= pos.getZ() - expand && worldPoint.z <= pos.getZ() + 1.0 + expand;
	}

	private static boolean isFullCube(BlockPos pos) {
		VoxelShape shape = blockModelShape(pos);
		if (shape == null || shape.isEmpty()) {
			return false;
		}
		List<AABB> boxes = shape.toAabbs();
		if (boxes.size() != 1) {
			return false;
		}
		AABB box = boxes.get(0);
		return nearly(box.minX, 0.0) && nearly(box.minY, 0.0) && nearly(box.minZ, 0.0)
			&& nearly(box.maxX, 1.0) && nearly(box.maxY, 1.0) && nearly(box.maxZ, 1.0);
	}

	private static VoxelShape blockModelShape(BlockPos pos) {
		if (pos == null || !ensureCurrentLevel()) {
			return null;
		}
		BlockState state = blockState(pos);
		if (state == null || state.isAir()) {
			BlockModelShape stored = storedShapeData(pos);
			if (stored != null) {
				VoxelShape storedShape = stored.toVoxelShape();
				if (storedShape != null && !storedShape.isEmpty()) {
					LAST_NON_AIR_SHAPES.put(pos.immutable(), storedShape);
					return storedShape;
				}
			}
			return LAST_NON_AIR_SHAPES.get(pos.immutable());
		}
		VoxelShape shape = currentNonAirShape(pos);
		if (shape != null && !shape.isEmpty()) {
			BlockModelShape data = BlockModelShape.fromVoxelShape(shape);
			setStoredShapeData(pos, data);
			LAST_NON_AIR_SHAPES.put(pos.immutable(), shape);
		}
		return shape;
	}

	private static boolean ensureCurrentLevel() {
		Minecraft mc = Minecraft.getInstance();
		Level level = mc != null ? mc.level : null;
		if (level == null) {
			return false;
		}
		if (cachedLevel != level) {
			cachedLevel = level;
			LAST_NON_AIR_SHAPES.clear();
		}
		return true;
	}

	private static VoxelShape currentNonAirShape(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		Level level = mc != null ? mc.level : null;
		if (level == null || pos == null) {
			return null;
		}
		BlockState state = level.getBlockState(pos);
		if (state == null || state.isAir()) {
			return null;
		}
		VoxelShape shape = state.getShape(level, pos, CollisionContext.empty());
		if (shape == null || shape.isEmpty()) {
			shape = state.getCollisionShape(level, pos, CollisionContext.empty());
		}
		return shape;
	}

	private static BlockModelShape storedShapeData(BlockPos pos) {
		WaypointManager manager = waypointManager();
		if (manager == null || pos == null) {
			return null;
		}
		Waypoint waypoint = manager.getWaypointAt(pos);
		if (waypoint == null) {
			return null;
		}
		if (waypoint.getType() == Waypoint.Type.NORMAL) {
			return waypoint.getBlockModelShape();
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			ClumpData clump = manager.getClumpData(waypoint.getId());
			ClumpData.Member member = clump != null ? clump.getMembersByPos().get(pos) : null;
			return member != null ? member.blockModelShape() : null;
		}
		return null;
	}

	private static void setStoredShapeData(BlockPos pos, BlockModelShape shape) {
		WaypointManager manager = waypointManager();
		if (manager == null || pos == null) {
			return;
		}
		Waypoint waypoint = manager.getWaypointAt(pos);
		if (waypoint == null) {
			return;
		}
		if (waypoint.getType() == Waypoint.Type.NORMAL) {
			if (!sameShape(waypoint.getBlockModelShape(), shape)) {
				waypoint.setBlockModelShape(shape);
			}
			return;
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			ClumpData clump = manager.getClumpData(waypoint.getId());
			ClumpData.Member member = clump != null ? clump.getMembersByPos().get(pos) : null;
			if (member != null && !sameShape(member.blockModelShape(), shape)) {
				clump.putMember(member.withBlockModelShape(shape));
			}
		}
	}

	private static void clearStoredShapeData() {
		WaypointManager manager = waypointManager();
		if (manager == null) {
			return;
		}
		for (Waypoint waypoint : manager.getInternal()) {
			if (waypoint == null) {
				continue;
			}
			waypoint.clearBlockModelShape();
			if (waypoint.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			ClumpData clump = manager.getClumpData(waypoint.getId());
			if (clump == null) {
				continue;
			}
			for (ClumpData.Member member : new ArrayList<>(clump.getMembersByPos().values())) {
				if (member != null) {
					clump.putMember(member.withBlockModelShape(null));
				}
			}
		}
	}

	private static boolean sameShape(BlockModelShape a, BlockModelShape b) {
		return a == null ? b == null : a.sameAs(b);
	}

	private static WaypointManager waypointManager() {
		try {
			return WaypointsClient.waypointManager;
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static BlockState blockState(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		Level level = mc != null ? mc.level : null;
		if (level == null || pos == null) {
			return null;
		}
		return level.getBlockState(pos);
	}

	private static void quad(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		Direction direction,
		BlockPos pos,
		Vec3 cameraPos,
		double minX,
		double minY,
		double minZ,
		double maxX,
		double maxY,
		double maxZ,
		int r,
		int g,
		int b,
		int alpha
	) {
		float x0 = coord(pos.getX(), minX, cameraPos.x);
		float y0 = coord(pos.getY(), minY, cameraPos.y);
		float z0 = coord(pos.getZ(), minZ, cameraPos.z);
		float x1 = coord(pos.getX(), maxX, cameraPos.x);
		float y1 = coord(pos.getY(), maxY, cameraPos.y);
		float z1 = coord(pos.getZ(), maxZ, cameraPos.z);
		switch (direction) {
			case NORTH -> {
				z0 = planeCoord(pos.getZ(), minZ, cameraPos.z, -1);
				vertexQuad(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, alpha);
			}
			case SOUTH -> {
				z1 = planeCoord(pos.getZ(), maxZ, cameraPos.z, 1);
				vertexQuad(pose, consumer, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, r, g, b, alpha);
			}
			case WEST -> {
				x0 = planeCoord(pos.getX(), minX, cameraPos.x, -1);
				vertexQuad(pose, consumer, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, r, g, b, alpha);
			}
			case EAST -> {
				x1 = planeCoord(pos.getX(), maxX, cameraPos.x, 1);
				vertexQuad(pose, consumer, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, alpha);
			}
			case DOWN -> {
				y0 = planeCoord(pos.getY(), minY, cameraPos.y, -1);
				vertexQuad(pose, consumer, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, r, g, b, alpha);
			}
			case UP -> {
				y1 = planeCoord(pos.getY(), maxY, cameraPos.y, 1);
				vertexQuad(pose, consumer, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, alpha);
			}
		}
	}

	private static void vertexQuad(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		float x1,
		float y1,
		float z1,
		float x2,
		float y2,
		float z2,
		float x3,
		float y3,
		float z3,
		float x4,
		float y4,
		float z4,
		int r,
		int g,
		int b,
		int alpha
	) {
		consumer.addVertex(pose, x1, y1, z1).setColor(r, g, b, alpha);
		consumer.addVertex(pose, x4, y4, z4).setColor(r, g, b, alpha);
		consumer.addVertex(pose, x3, y3, z3).setColor(r, g, b, alpha);
		consumer.addVertex(pose, x2, y2, z2).setColor(r, g, b, alpha);
	}

	private static float coord(int blockCoord, double localCoord, double cameraCoord) {
		return (float) (blockCoord + localCoord - cameraCoord);
	}

	private static float planeCoord(int blockCoord, double localCoord, double cameraCoord, int normal) {
		return (float) (blockCoord + localCoord - cameraCoord + normal * EXPAND);
	}

	private static float modelCoord(int blockCoord, double localCoord, double cameraCoord) {
		double offset = localCoord < 0.5 ? -EXPAND : (localCoord > 0.5 ? EXPAND : 0.0);
		return (float) (blockCoord + localCoord - cameraCoord + offset);
	}

	private static boolean nearly(double a, double b) {
		return Math.abs(a - b) <= 0.000001;
	}
}
