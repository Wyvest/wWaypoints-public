package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Local union queries keep partial clump joins independent of block/model identity. */
final class BlockModelClumpBoundary {
	private static final double SAMPLE = 0.0000001;
	private final List<AABB> boxes;

	BlockModelClumpBoundary(List<AABB> boxes) {
		this.boxes = boxes;
	}

	static BlockModelClumpBoundary at(BlockPos pos, List<AABB> own, Set<BlockPos> clump) {
		List<AABB> boxes = new ArrayList<>(own);
		if (clump != null) {
			for (int x = -1; x <= 1; x++) {
				for (int y = -1; y <= 1; y++) {
					for (int z = -1; z <= 1; z++) {
						if (x == 0 && y == 0 && z == 0) continue;
						BlockPos neighbor = pos.offset(x, y, z);
						if (!clump.contains(neighbor)) continue;
						VoxelShape shape = BlockModelHighlightShapeCache.shape(neighbor);
						List<AABB> neighborBoxes = shape == null || shape.isEmpty()
							? List.of(new AABB(0, 0, 0, 1, 1, 1)) : shape.toAabbs();
						for (AABB box : neighborBoxes) boxes.add(box.move(x, y, z));
					}
				}
			}
		}
		return new BlockModelClumpBoundary(boxes);
	}

	void subdivide(List<Double> xs, List<Double> ys, List<Double> zs) {
		for (AABB box : boxes) {
			addInside(xs, box.minX); addInside(xs, box.maxX);
			addInside(ys, box.minY); addInside(ys, box.maxY);
			addInside(zs, box.minZ); addInside(zs, box.maxZ);
		}
	}

	private static void addInside(List<Double> coords, double value) {
		if (value <= coords.get(0) || value >= coords.get(coords.size() - 1)) return;
		for (double coord : coords) if (Math.abs(coord - value) < SAMPLE) return;
		coords.add(value);
		coords.sort(Double::compare);
	}

	boolean coversFace(Direction direction, double plane, double minA, double minB, double maxA, double maxB) {
		double a = (minA + maxA) * 0.5;
		double b = (minB + maxB) * 0.5;
		return switch (direction) {
			case WEST -> contains(plane - SAMPLE, b, a);
			case EAST -> contains(plane + SAMPLE, b, a);
			case DOWN -> contains(a, plane - SAMPLE, b);
			case UP -> contains(a, plane + SAMPLE, b);
			case NORTH -> contains(a, b, plane - SAMPLE);
			case SOUTH -> contains(a, b, plane + SAMPLE);
		};
	}

	EnumSet<Direction> edgeNormals(double x1, double y1, double z1, double x2, double y2, double z2) {
		double x = (x1 + x2) * 0.5;
		double y = (y1 + y2) * 0.5;
		double z = (z1 + z2) * 0.5;
		if (x1 != x2) return normals(
			contains(x, y - SAMPLE, z - SAMPLE), contains(x, y + SAMPLE, z - SAMPLE),
			contains(x, y - SAMPLE, z + SAMPLE), contains(x, y + SAMPLE, z + SAMPLE),
			Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH);
		if (y1 != y2) return normals(
			contains(x - SAMPLE, y, z - SAMPLE), contains(x + SAMPLE, y, z - SAMPLE),
			contains(x - SAMPLE, y, z + SAMPLE), contains(x + SAMPLE, y, z + SAMPLE),
			Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH);
		return normals(
			contains(x - SAMPLE, y - SAMPLE, z), contains(x + SAMPLE, y - SAMPLE, z),
			contains(x - SAMPLE, y + SAMPLE, z), contains(x + SAMPLE, y + SAMPLE, z),
			Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP);
	}

	private static EnumSet<Direction> normals(boolean nn, boolean pn, boolean np, boolean pp,
		Direction negativeA, Direction positiveA, Direction negativeB, Direction positiveB) {
		EnumSet<Direction> result = EnumSet.noneOf(Direction.class);
		if (nn != pn) result.add(nn ? positiveA : negativeA);
		if (np != pp) result.add(np ? positiveA : negativeA);
		if (nn != np) result.add(nn ? positiveB : negativeB);
		if (pn != pp) result.add(pn ? positiveB : negativeB);
		return result;
	}

	private boolean contains(double x, double y, double z) {
		for (AABB box : boxes) {
			if (x > box.minX && x < box.maxX && y > box.minY && y < box.maxY
				&& z > box.minZ && z < box.maxZ) return true;
		}
		return false;
	}
}
