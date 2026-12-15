package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/** Exposed faces and outline segments in block-local coordinates, independent of paint and camera. */
final class BlockModelSurface {
	static final double EXPAND = 0.002;

	record Face(Direction direction, double x0, double y0, double z0, double x1, double y1, double z1) {}
	record Segment(double x0, double y0, double z0, double x1, double y1, double z1) {}

	@FunctionalInterface
	interface FaceSink {
		void face(Direction direction, double x0, double y0, double z0, double x1, double y1, double z1);
	}

	private final Face[] faces;
	private final BlockModelClumpBoundary boundary;
	private Segment[] outline;

	BlockModelSurface(BlockPos pos, List<AABB> boxes, Set<BlockPos> clump) {
		List<Face> result = new ArrayList<>();
		boundary = visitFaces(pos, boxes, clump, (direction, x0, y0, z0, x1, y1, z1) ->
			result.add(new Face(direction, x0, y0, z0, x1, y1, z1)));
		faces = result.toArray(Face[]::new);
	}

	Face[] faces() {
		return faces;
	}

	Segment[] outline() {
		if (outline != null) return outline;
		Set<ModelEdgeKey> edges = new HashSet<>();
		for (Face face : faces) addFaceEdges(edges, face);
		List<Segment> result = new ArrayList<>();
		for (ModelEdgeKey edge : edges) {
			ModelPoint a = edge.a();
			ModelPoint b = edge.b();
			var normals = boundary.edgeNormals(a.x(), a.y(), a.z(), b.x(), b.y(), b.z());
			if (normals.size() < 2) continue;
			double offsetX = 0, offsetY = 0, offsetZ = 0;
			for (Direction normal : normals) {
				offsetX += normal.getStepX() * EXPAND;
				offsetY += normal.getStepY() * EXPAND;
				offsetZ += normal.getStepZ() * EXPAND;
			}
			result.add(new Segment(a.x() + offsetX, a.y() + offsetY, a.z() + offsetZ,
				b.x() + offsetX, b.y() + offsetY, b.z() + offsetZ));
		}
		outline = result.toArray(Segment[]::new);
		return outline;
	}

	static BlockModelClumpBoundary visitFaces(BlockPos pos, List<AABB> boxes, Set<BlockPos> clumpPositions, FaceSink sink) {
		List<Double> xs = shapeCoords(boxes, Direction.Axis.X);
		List<Double> ys = shapeCoords(boxes, Direction.Axis.Y);
		List<Double> zs = shapeCoords(boxes, Direction.Axis.Z);
		BlockModelClumpBoundary boundary = BlockModelClumpBoundary.at(pos, boxes, clumpPositions);
		boundary.subdivide(xs, ys, zs);
		boolean[][][] occupied = occupancy(boxes, xs, ys, zs);
		for (int x = 0; x < xs.size() - 1; x++) {
			for (int y = 0; y < ys.size() - 1; y++) {
				for (int z = 0; z < zs.size() - 1; z++) {
					if (!occupied[x][y][z]) {
						continue;
					}
					visitCell(boundary, occupied, xs, ys, zs, x, y, z, sink);
				}
			}
		}
		return boundary;
	}

	// Clumps can occlude even a single box. Leave joins and degenerate models to the union path.
	static boolean isStandaloneBox(List<AABB> boxes, Set<BlockPos> clump) {
		if (clump != null || boxes.size() != 1) return false;
		AABB b = boxes.get(0);
		return !nearly(b.minX, b.maxX) && !nearly(b.minY, b.maxY) && !nearly(b.minZ, b.maxZ);
	}

	private static boolean nearly(double a, double b) {
		return Math.abs(a - b) <= 0.000001;
	}

	private static List<Double> shapeCoords(List<AABB> boxes, Direction.Axis axis) {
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

	private static void visitCell(BlockModelClumpBoundary boundary, boolean[][][] occupied,
		List<Double> xs, List<Double> ys, List<Double> zs, int x, int y, int z, FaceSink sink) {
		double x0 = xs.get(x);
		double x1 = xs.get(x + 1);
		double y0 = ys.get(y);
		double y1 = ys.get(y + 1);
		double z0 = zs.get(z);
		double z1 = zs.get(z + 1);
		if (empty(occupied, x, y, z - 1) && !boundary.coversFace(Direction.NORTH, z0, x0, y0, x1, y1)) {
			sink.face(Direction.NORTH, x0, y0, z0, x1, y1, z0);
		}
		if (empty(occupied, x, y, z + 1) && !boundary.coversFace(Direction.SOUTH, z1, x0, y0, x1, y1)) {
			sink.face(Direction.SOUTH, x0, y0, z1, x1, y1, z1);
		}
		if (empty(occupied, x - 1, y, z) && !boundary.coversFace(Direction.WEST, x0, z0, y0, z1, y1)) {
			sink.face(Direction.WEST, x0, y0, z0, x0, y1, z1);
		}
		if (empty(occupied, x + 1, y, z) && !boundary.coversFace(Direction.EAST, x1, z0, y0, z1, y1)) {
			sink.face(Direction.EAST, x1, y0, z0, x1, y1, z1);
		}
		if (empty(occupied, x, y - 1, z) && !boundary.coversFace(Direction.DOWN, y0, x0, z0, x1, z1)) {
			sink.face(Direction.DOWN, x0, y0, z0, x1, y0, z1);
		}
		if (empty(occupied, x, y + 1, z) && !boundary.coversFace(Direction.UP, y1, x0, z0, x1, z1)) {
			sink.face(Direction.UP, x0, y1, z0, x1, y1, z1);
		}
	}

	private static void addFaceEdges(Set<ModelEdgeKey> edges, Face face) {
		ModelPoint a = new ModelPoint(face.x0, face.y0, face.z0);
		ModelPoint c = new ModelPoint(face.x1, face.y1, face.z1);
		// Each face is flat along its normal. The other two axes span the rectangle.
		ModelPoint b = face.direction.getAxis() == Direction.Axis.X
			? new ModelPoint(face.x0, face.y1, face.z0) : new ModelPoint(face.x1, face.y0, face.z0);
		ModelPoint d = face.direction.getAxis() == Direction.Axis.Z
			? new ModelPoint(face.x0, face.y1, face.z0) : new ModelPoint(face.x0, face.y0, face.z1);
		// Keep the smaller endpoint first so adjacent cells agree on their shared edge.
		edges.add(new ModelEdgeKey(a, b));
		edges.add(new ModelEdgeKey(b, c));
		edges.add(new ModelEdgeKey(d, c));
		edges.add(new ModelEdgeKey(a, d));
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
}
