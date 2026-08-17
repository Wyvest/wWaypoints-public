package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Tests whether adjacent clump model faces and edges fully cover a boundary. */
final class BlockModelHighlightFaceCoverage {
	private BlockModelHighlightFaceCoverage() {
	}

	static boolean faceOnSharedClumpFace(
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

	static boolean sameBlockNeighborCoversHorizontalFace(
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
		VoxelShape shape = BlockModelHighlightShapeCache.shape(neighbor);
		return shape != null && !shape.isEmpty() && rectsCover(minX, minZ, maxX, maxZ, horizontalProjectionRects(shape.toAabbs()));
	}

	static boolean sameBlockNeighborCoversHorizontalEdge(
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
		VoxelShape shape = BlockModelHighlightShapeCache.shape(neighbor);
		return shape != null && !shape.isEmpty() && edgeCovered(x1, z1, x2, z2, horizontalProjectionRects(shape.toAabbs()));
	}

	static boolean sameBlockClumpNeighbor(BlockPos pos, BlockPos neighbor, Set<BlockPos> clumpPositions) {
		if (pos == null || neighbor == null || clumpPositions == null || !clumpPositions.contains(neighbor)) {
			return false;
		}
		BlockState state = BlockModelHighlightShapeCache.blockState(pos);
		BlockState neighborState = BlockModelHighlightShapeCache.blockState(neighbor);
		return state != null && neighborState != null
			&& !state.isAir() && !neighborState.isAir()
			&& state.getBlock() == neighborState.getBlock();
	}

	static boolean neighborCoversFace(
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
		VoxelShape shape = BlockModelHighlightShapeCache.shape(neighbor);
		if (shape == null || shape.isEmpty()) {
			return false;
		}
		List<FaceRect> rects = boundaryRects(shape.toAabbs(), direction);
		return rectsCover(minA, minB, maxA, maxB, rects);
	}

	static boolean neighborCoversEdge(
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
		VoxelShape shape = BlockModelHighlightShapeCache.shape(neighbor);
		if (shape == null || shape.isEmpty()) {
			return false;
		}
		if (BlockModelHighlightShapeCache.isFullCube(neighbor)) {
			return false;
		}
		return edgeCovered(a1, b1, a2, b2, boundaryRects(shape.toAabbs(), direction));
	}

	private record FaceRect(double minA, double minB, double maxA, double maxB) {}

	static List<FaceRect> boundaryRects(List<AABB> boxes, Direction direction) {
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

	static List<FaceRect> horizontalProjectionRects(List<AABB> boxes) {
		List<FaceRect> rects = new ArrayList<>();
		for (AABB box : boxes) {
			if (box != null) {
				rects.add(new FaceRect(box.minX, box.minZ, box.maxX, box.maxZ));
			}
		}
		return rects;
	}

	static boolean rectsCover(double minA, double minB, double maxA, double maxB, List<FaceRect> rects) {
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

	static boolean edgeCovered(double a1, double b1, double a2, double b2, List<FaceRect> rects) {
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

	static boolean lineCovered(double constant, double min, double max, boolean alongA, List<FaceRect> rects) {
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

	static boolean pointCovered(double a, double b, List<FaceRect> rects) {
		for (FaceRect rect : rects) {
			if (a > rect.minA() && a < rect.maxA() && b > rect.minB() && b < rect.maxB()) {
				return true;
			}
		}
		return false;
	}

	static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}


	private static void addCoord(List<Double> coords, double coord) {
		for (double existing : coords) if (nearly(existing, coord)) return;
		coords.add(coord);
	}

	private static double midpoint(double first, double second) {
		return (first + second) * 0.5;
	}

	private static boolean nearly(double first, double second) {
		return Math.abs(first - second) <= 0.000001;
	}
}
