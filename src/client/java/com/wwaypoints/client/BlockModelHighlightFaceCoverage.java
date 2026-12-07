package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Tests whether adjacent clump model faces fully cover a boundary. */
final class BlockModelHighlightFaceCoverage {
	private BlockModelHighlightFaceCoverage() {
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
