package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Merged model edges with enclosed corner supports omitted from outlines only. */
final class ClumpModelOutline {
	private static final double EXPAND = 0.002;
	private static final double PRECISION = 1_000_000;
	private static final Map<Map<BlockPos, List<AABB>>, List<Edge>> CACHE = new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Map<BlockPos, List<AABB>>, List<Edge>> entry) {
			return size() > 16;
		}
	};

	private ClumpModelOutline() {}

	static void render(PoseStack.Pose pose, VertexConsumer consumer, Set<BlockPos> positions,
		Vec3 camera, int rgb, int alpha, float width) {
		Map<BlockPos, List<AABB>> bounds = new HashMap<>();
		for (BlockPos pos : positions) {
			VoxelShape shape = BlockModelHighlightShapeCache.shape(pos);
			List<AABB> boxes = shape == null || shape.isEmpty()
				? List.of(new AABB(0, 0, 0, 1, 1, 1)) : shape.toAabbs();
			bounds.put(pos.immutable(), boxes);
		}
		List<Edge> edges = CACHE.computeIfAbsent(Map.copyOf(bounds), key -> build(ClumpInteriorSupports.outlineBoxes(key)));
		for (Edge edge : edges) {
			WaypointWorldRenderer.line(pose, consumer,
				(float) (edge.x1 - camera.x), (float) (edge.y1 - camera.y), (float) (edge.z1 - camera.z),
				(float) (edge.x2 - camera.x), (float) (edge.y2 - camera.y), (float) (edge.z2 - camera.z),
				(rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, alpha, width);
		}
	}

	static List<Edge> build(List<AABB> modelBoxes) {
		List<AABB> boxes = modelBoxes.stream().map(box -> box.inflate(EXPAND)).toList();
		Map<Line, List<Interval>> lines = new HashMap<>();
		for (AABB own : boxes) {
			// Only touching boxes can affect this model piece's boundary. Avoid a whole-clump voxel grid.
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
		List<Edge> result = new ArrayList<>();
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
		return List.copyOf(result);
	}

	private static boolean touches(AABB a, AABB b) {
		return a.minX <= b.maxX && a.maxX >= b.minX && a.minY <= b.maxY && a.maxY >= b.minY
			&& a.minZ <= b.maxZ && a.maxZ >= b.minZ;
	}

	private static long quantize(double value) { return Math.round(value * PRECISION); }

	record Edge(double x1, double y1, double z1, double x2, double y2, double z2) {}
	private record Interval(long min, long max) {}
	private record Line(int axis, long a, long b) {
		Edge edge(long min, long max) {
			double lo = min / PRECISION, hi = max / PRECISION, u = a / PRECISION, v = b / PRECISION;
			return switch (axis) {
				case 0 -> new Edge(lo, u, v, hi, u, v);
				case 1 -> new Edge(u, lo, v, u, hi, v);
				default -> new Edge(u, v, lo, u, v, hi);
			};
		}
	}
}
