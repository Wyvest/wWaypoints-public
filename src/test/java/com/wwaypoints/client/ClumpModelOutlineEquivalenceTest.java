package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

/** Compares the outline with the original builder, which compared every box with every other box. */
class ClumpModelOutlineEquivalenceTest {
	private static final double EXPAND = 0.002;

	@Test
	void outlinesMatchTheOriginalBuilder() {
		List<AABB> platform = new ArrayList<>();
		for (int x = -3; x < 3; x++) for (int z = -3; z < 3; z++) platform.add(block(x, -1, z));
		assertUnchanged(platform);
		assertUnchanged(List.of(block(0, 0, 0), block(1, 0, 0), block(0, 0, 1)));
		assertUnchanged(List.of(block(0, 0, 0), block(1, 1, 1), block(3, 0, 0), block(-20, 4, 9)));
		assertUnchanged(List.of());
		// Gaps just inside and just outside the joined distance.
		assertUnchanged(List.of(block(0, 0, 0), new AABB(1.0039, 0, 0, 2, 1, 1), new AABB(-1, 0, 0, -0.0041, 1, 1)));
		// A tall and a wide shape next to small ones.
		assertUnchanged(List.of(new AABB(0, 0, 0, 1, 1.5, 1), new AABB(-2, 0, -2, 3, 0.25, 3), new AABB(2.5, 0.25, 2.5, 2.75, 1, 2.75)));
	}

	@Test
	void scatteredModelsMatchTheOriginalBuilder() {
		Random random = new Random(42);
		for (int origin : new int[] {0, -40, 29_999_000, -29_999_000}) {
			for (int round = 0; round < 6; round++) {
				List<AABB> boxes = new ArrayList<>();
				for (int i = 0; i < 60; i++) {
					int x = origin + random.nextInt(6) - 3, y = random.nextInt(4) - 62, z = origin + random.nextInt(6) - 3;
					switch (random.nextInt(4)) {
						case 0 -> boxes.add(block(x, y, z));
						case 1 -> boxes.add(new AABB(x, y, z, x + 1, y + 0.5, z + 1));
						case 2 -> boxes.add(new AABB(x + 0.375, y, z + 0.375, x + 0.625, y + 1.5, z + 0.625));
						default -> {
							boxes.add(new AABB(x, y, z, x + 1, y + 0.5, z + 1));
							boxes.add(new AABB(x + 0.5, y + 0.5, z, x + 1, y + 1, z + 1));
						}
					}
				}
				assertUnchanged(boxes);
			}
		}
	}

	@Test
	void aLargeClumpOnlyComparesNeighbours() {
		List<AABB> boxes = new ArrayList<>();
		for (int x = 0; x < 100; x++) for (int z = 0; z < 100; z++) boxes.add(block(x * 5, 0, z * 5).inflate(EXPAND));
		var index = new ClumpModelOutline.BoxIndex(boxes);
		for (AABB box : boxes) assertEquals(List.of(box), index.near(box));
	}

	private static AABB block(int x, int y, int z) { return new AABB(x, y, z, x + 1, y + 1, z + 1); }

	private static void assertUnchanged(List<AABB> boxes) {
		assertEquals(original(boxes), ClumpModelOutline.build(boxes));
	}

	private static List<ClumpModelOutline.Edge> original(List<AABB> modelBoxes) {
		List<AABB> boxes = modelBoxes.stream().map(box -> box.inflate(EXPAND)).toList();
		Map<Line, List<Interval>> lines = new HashMap<>();
		for (AABB own : boxes) {
			VoxelShape union = Shapes.empty();
			for (AABB box : boxes) {
				if (touches(own, box)) union = Shapes.joinUnoptimized(union, Shapes.create(box), BooleanOp.OR);
			}
			union.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
				int axis = x1 != x2 ? 0 : y1 != y2 ? 1 : 2;
				double a = axis == 0 ? y1 : x1;
				double b = axis == 2 ? y1 : z1;
				double minA = axis == 0 ? own.minY : own.minX;
				double maxA = axis == 0 ? own.maxY : own.maxX;
				double minB = axis == 2 ? own.minY : own.minZ;
				double maxB = axis == 2 ? own.maxY : own.maxZ;
				if (a < minA || a > maxA || b < minB || b > maxB) return;
				double start = axis == 0 ? x1 : axis == 1 ? y1 : z1;
				double end = axis == 0 ? x2 : axis == 1 ? y2 : z2;
				double min = axis == 0 ? own.minX : axis == 1 ? own.minY : own.minZ;
				double max = axis == 0 ? own.maxX : axis == 1 ? own.maxY : own.maxZ;
				long lo = quantize(Math.max(min, Math.min(start, end)));
				long hi = quantize(Math.min(max, Math.max(start, end)));
				if (lo < hi) lines.computeIfAbsent(new Line(axis, quantize(a), quantize(b)), ignored -> new ArrayList<>())
					.add(new Interval(lo, hi));
			});
		}
		List<ClumpModelOutline.Edge> result = new ArrayList<>();
		lines.forEach((line, intervals) -> {
			intervals.sort(Comparator.comparingLong(Interval::min));
			long min = intervals.get(0).min;
			long max = intervals.get(0).max;
			for (int i = 1; i < intervals.size(); i++) {
				Interval next = intervals.get(i);
				if (next.min <= max) max = Math.max(max, next.max);
				else {
					result.add(line.edge(min, max));
					min = next.min;
					max = next.max;
				}
			}
			result.add(line.edge(min, max));
		});
		return result;
	}

	private static boolean touches(AABB a, AABB b) {
		return a.minX <= b.maxX && a.maxX >= b.minX && a.minY <= b.maxY && a.maxY >= b.minY
			&& a.minZ <= b.maxZ && a.maxZ >= b.minZ;
	}

	private static long quantize(double value) { return Math.round(value * 1_000_000); }

	private record Interval(long min, long max) {}
	private record Line(int axis, long a, long b) {
		ClumpModelOutline.Edge edge(long min, long max) {
			double lo = min / 1_000_000.0, hi = max / 1_000_000.0, u = a / 1_000_000.0, v = b / 1_000_000.0;
			return switch (axis) {
				case 0 -> new ClumpModelOutline.Edge(lo, u, v, hi, u, v);
				case 1 -> new ClumpModelOutline.Edge(u, lo, v, u, hi, v);
				default -> new ClumpModelOutline.Edge(u, v, lo, u, v, hi);
			};
		}
	}
}
