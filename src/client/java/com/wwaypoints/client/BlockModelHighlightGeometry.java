package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BlockModelHighlightGeometry {
	private static final double EXPAND = 0.002;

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
		VoxelShape shape = BlockModelHighlightShapeCache.shape(pos);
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
		VoxelShape shape = BlockModelHighlightShapeCache.shape(pos);
		return shape != null && !shape.isEmpty();
	}

	static boolean isFullCubeShape(BlockPos pos) {
		return BlockModelHighlightShapeCache.isFullCube(pos);
	}

	static boolean neighborCoversFullFace(BlockPos pos, Set<BlockPos> clumpPositions, Direction direction) {
		return BlockModelHighlightFaceCoverage.neighborCoversFace(pos, clumpPositions, direction, 0.0, 0.0, 1.0, 1.0);
	}

	public static void clearLastAirShapeCache() {
		BlockModelHighlightShapeCache.clear();
	}

	static void refreshShapeCache(BlockPos pos) {
		BlockModelHighlightShapeCache.refresh(pos, null);
	}

	static void refreshShapeCache(BlockPos pos, BlockModelShape fallbackShape) {
		BlockModelHighlightShapeCache.refresh(pos, fallbackShape);
	}

	public static BlockModelShape captureCurrentShapeData(BlockPos pos) {
		return BlockModelHighlightShapeCache.captureCurrent(pos);
	}

	static BlockModelShape captureCurrentOrStoredShapeData(BlockPos pos, BlockModelShape stored) {
		return BlockModelHighlightShapeCache.captureCurrentOrStored(pos, stored);
	}

	private static boolean renderOutline(PoseStack matrices, VertexConsumer consumer, BlockPos pos, Vec3 cameraPos, int rgb, int alpha, float lineWidth, Set<BlockPos> clumpPositions) {
		VoxelShape shape = BlockModelHighlightShapeCache.shape(pos);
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
			return BlockModelHighlightFaceCoverage.sameBlockClumpNeighbor(pos, pos.below(), clumpPositions)
				|| BlockModelHighlightFaceCoverage.sameBlockNeighborCoversHorizontalEdge(pos, clumpPositions, Direction.DOWN, x1, z1, x2, z2)
				|| BlockModelHighlightFaceCoverage.neighborCoversEdge(pos, clumpPositions, Direction.DOWN, x1, z1, x2, z2);
		}
		if (nearly(y1, 1.0) && nearly(y2, 1.0)) {
			return BlockModelHighlightFaceCoverage.sameBlockClumpNeighbor(pos, pos.above(), clumpPositions)
				|| BlockModelHighlightFaceCoverage.sameBlockNeighborCoversHorizontalEdge(pos, clumpPositions, Direction.UP, x1, z1, x2, z2)
				|| BlockModelHighlightFaceCoverage.neighborCoversEdge(pos, clumpPositions, Direction.UP, x1, z1, x2, z2);
		}
		if (nearly(x1, 0.0) && nearly(x2, 0.0)) {
			return BlockModelHighlightFaceCoverage.neighborCoversEdge(pos, clumpPositions, Direction.WEST, y1, z1, y2, z2);
		}
		if (nearly(x1, 1.0) && nearly(x2, 1.0)) {
			return BlockModelHighlightFaceCoverage.neighborCoversEdge(pos, clumpPositions, Direction.EAST, y1, z1, y2, z2);
		}
		if (nearly(z1, 0.0) && nearly(z2, 0.0)) {
			return BlockModelHighlightFaceCoverage.neighborCoversEdge(pos, clumpPositions, Direction.NORTH, x1, y1, x2, y2);
		}
		if (nearly(z1, 1.0) && nearly(z2, 1.0)) {
			return BlockModelHighlightFaceCoverage.neighborCoversEdge(pos, clumpPositions, Direction.SOUTH, x1, y1, x2, y2);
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
		if (empty(occupied, x, y, z - 1) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.NORTH, z0, x0, y0, x1, y1)) {
			quad(pose, consumer, Direction.NORTH, pos, cameraPos, x0, y0, z0, x1, y1, z0, r, g, b, alpha);
		}
		if (empty(occupied, x, y, z + 1) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.SOUTH, z1, x0, y0, x1, y1)) {
			quad(pose, consumer, Direction.SOUTH, pos, cameraPos, x0, y0, z1, x1, y1, z1, r, g, b, alpha);
		}
		if (empty(occupied, x - 1, y, z) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.WEST, x0, z0, y0, z1, y1)) {
			quad(pose, consumer, Direction.WEST, pos, cameraPos, x0, y0, z0, x0, y1, z1, r, g, b, alpha);
		}
		if (empty(occupied, x + 1, y, z) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.EAST, x1, z0, y0, z1, y1)) {
			quad(pose, consumer, Direction.EAST, pos, cameraPos, x1, y0, z0, x1, y1, z1, r, g, b, alpha);
		}
		if (empty(occupied, x, y - 1, z) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.DOWN, y0, x0, z0, x1, z1)) {
			quad(pose, consumer, Direction.DOWN, pos, cameraPos, x0, y0, z0, x1, y0, z1, r, g, b, alpha);
		}
		if (empty(occupied, x, y + 1, z) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.UP, y1, x0, z0, x1, z1)) {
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
		if (empty(occupied, x, y, z - 1) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.NORTH, z0, x0, y0, x1, y1)) {
			addFaceEdges(edges, Direction.NORTH, x0, y0, z0, x1, y1, z0);
		}
		if (empty(occupied, x, y, z + 1) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.SOUTH, z1, x0, y0, x1, y1)) {
			addFaceEdges(edges, Direction.SOUTH, x0, y0, z1, x1, y1, z1);
		}
		if (empty(occupied, x - 1, y, z) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.WEST, x0, z0, y0, z1, y1)) {
			addFaceEdges(edges, Direction.WEST, x0, y0, z0, x0, y1, z1);
		}
		if (empty(occupied, x + 1, y, z) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.EAST, x1, z0, y0, z1, y1)) {
			addFaceEdges(edges, Direction.EAST, x1, y0, z0, x1, y1, z1);
		}
		if (empty(occupied, x, y - 1, z) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.DOWN, y0, x0, z0, x1, z1)) {
			addFaceEdges(edges, Direction.DOWN, x0, y0, z0, x1, y0, z1);
		}
		if (empty(occupied, x, y + 1, z) && !BlockModelHighlightFaceCoverage.faceOnSharedClumpFace(pos, clumpPositions, Direction.UP, y1, x0, z0, x1, z1)) {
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


	static boolean allFullCube(Set<BlockPos> positions) {
		return BlockModelHighlightShapeCache.allFullCube(positions);
	}

	static boolean containsPoint(BlockPos pos, Vec3 worldPoint, double expand) {
		return BlockModelHighlightShapeCache.containsPoint(pos, worldPoint, expand);
	}

	static boolean containsPoint(Set<BlockPos> positions, Vec3 worldPoint, double expand) {
		return BlockModelHighlightShapeCache.containsPoint(positions, worldPoint, expand);
	}

	static boolean containsPointOrFallback(BlockPos pos, Vec3 worldPoint, double expand) {
		return BlockModelHighlightShapeCache.containsPointOrFallback(pos, worldPoint, expand);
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
		CompatVertex.positionColor(consumer, pose, x1, y1, z1, r, g, b, alpha);
		CompatVertex.positionColor(consumer, pose, x4, y4, z4, r, g, b, alpha);
		CompatVertex.positionColor(consumer, pose, x3, y3, z3, r, g, b, alpha);
		CompatVertex.positionColor(consumer, pose, x2, y2, z2, r, g, b, alpha);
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
