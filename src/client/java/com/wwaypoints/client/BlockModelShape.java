package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BlockModelShape {
	private static final double EPSILON = 0.000001;
	public List<Box> boxes;

	public BlockModelShape() {
		this.boxes = new ArrayList<>();
	}

	private BlockModelShape(List<Box> boxes) {
		this.boxes = boxes;
	}

	public static BlockModelShape fromVoxelShape(VoxelShape shape) {
		if (shape == null || shape.isEmpty()) {
			return null;
		}
		List<Box> boxes = new ArrayList<>();
		for (AABB aabb : shape.toAabbs()) {
			Box box = Box.normalized(aabb.minX, aabb.minY, aabb.minZ, aabb.maxX, aabb.maxY, aabb.maxZ);
			if (box != null) {
				boxes.add(box);
			}
		}
		return boxes.isEmpty() ? null : new BlockModelShape(canonical(boxes));
	}

	public static BlockModelShape copy(BlockModelShape source) {
		return source != null ? source.copy() : null;
	}

	public static BlockModelShape fromJson(Gson gson, JsonElement element) {
		if (gson == null || element == null || !element.isJsonObject()) {
			return null;
		}
		try {
			BlockModelShape shape = gson.fromJson(element, BlockModelShape.class);
			return shape != null ? shape.copy() : null;
		} catch (Exception ignored) {
			return null;
		}
	}

	public BlockModelShape copy() {
		List<Box> out = new ArrayList<>();
		for (Box box : safeBoxes()) {
			out.add(box.copy());
		}
		return out.isEmpty() ? null : new BlockModelShape(out);
	}

	public BlockModelShape rotatedY(int quarterTurnsClockwise) {
		int turns = Math.floorMod(quarterTurnsClockwise, 4);
		if (turns == 0) {
			return copy();
		}
		List<Box> out = new ArrayList<>();
		for (Box box : safeBoxes()) {
			double minX = box.minX;
			double maxX = box.maxX;
			double minZ = box.minZ;
			double maxZ = box.maxZ;
			for (int i = 0; i < turns; i++) {
				double nextMinX = 1.0 - maxZ;
				double nextMaxX = 1.0 - minZ;
				double nextMinZ = minX;
				double nextMaxZ = maxX;
				minX = nextMinX;
				maxX = nextMaxX;
				minZ = nextMinZ;
				maxZ = nextMaxZ;
			}
			Box rotated = Box.normalized(minX, box.minY, minZ, maxX, box.maxY, maxZ);
			if (rotated != null) {
				out.add(rotated);
			}
		}
		return out.isEmpty() ? null : new BlockModelShape(canonical(out));
	}

	public VoxelShape toVoxelShape() {
		VoxelShape shape = Shapes.empty();
		for (Box box : safeBoxes()) {
			shape = Shapes.or(shape, Shapes.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
		}
		return shape;
	}

	public boolean sameAs(BlockModelShape other) {
		if (sameCoordinates(other)) return true;
		List<Box> a = safeBoxes();
		List<Box> b = other != null ? other.safeBoxes() : List.of();
		if (a.size() != b.size()) {
			return false;
		}
		for (int i = 0; i < a.size(); i++) {
			if (!a.get(i).sameAs(b.get(i))) {
				return false;
			}
		}
		return true;
	}

	// Loaded models normally already have canonical box order. An exact match needs no normalization.
	boolean sameCoordinates(BlockModelShape other) {
		if (other == null || boxes == null || other.boxes == null || boxes.size() != other.boxes.size()) return false;
		for (int i = 0; i < boxes.size(); i++) {
			Box a = boxes.get(i);
			Box b = other.boxes.get(i);
			if (a == null || b == null || a.minX != b.minX || a.minY != b.minY || a.minZ != b.minZ
				|| a.maxX != b.maxX || a.maxY != b.maxY || a.maxZ != b.maxZ) return false;
		}
		return true;
	}

	private List<Box> safeBoxes() {
		return canonical(boxes);
	}

	private static List<Box> canonical(List<Box> source) {
		List<Box> out = new ArrayList<>();
		if (source != null) {
			for (Box box : source) {
				if (box == null) {
					continue;
				}
				Box normalized = Box.normalized(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
				if (normalized != null) {
					out.add(normalized);
				}
			}
		}
		out.sort(Comparator
			.comparingDouble((Box box) -> box.minX)
			.thenComparingDouble(box -> box.minY)
			.thenComparingDouble(box -> box.minZ)
			.thenComparingDouble(box -> box.maxX)
			.thenComparingDouble(box -> box.maxY)
			.thenComparingDouble(box -> box.maxZ));
		return out;
	}

	private static boolean nearly(double a, double b) {
		return Math.abs(a - b) <= EPSILON;
	}

	public static final class Box {
		public double minX;
		public double minY;
		public double minZ;
		public double maxX;
		public double maxY;
		public double maxZ;

		public Box() {
		}

		private Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
			this.minX = minX;
			this.minY = minY;
			this.minZ = minZ;
			this.maxX = maxX;
			this.maxY = maxY;
			this.maxZ = maxZ;
		}

		private static Box normalized(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
			double x0 = clamp(Math.min(minX, maxX));
			double y0 = clamp(Math.min(minY, maxY));
			double z0 = clamp(Math.min(minZ, maxZ));
			double x1 = clamp(Math.max(minX, maxX));
			double y1 = clamp(Math.max(minY, maxY));
			double z1 = clamp(Math.max(minZ, maxZ));
			if (x1 - x0 <= EPSILON || y1 - y0 <= EPSILON || z1 - z0 <= EPSILON) {
				return null;
			}
			return new Box(x0, y0, z0, x1, y1, z1);
		}

		private Box copy() {
			return new Box(minX, minY, minZ, maxX, maxY, maxZ);
		}

		private boolean sameAs(Box other) {
			return other != null
				&& nearly(minX, other.minX)
				&& nearly(minY, other.minY)
				&& nearly(minZ, other.minZ)
				&& nearly(maxX, other.maxX)
				&& nearly(maxY, other.maxY)
				&& nearly(maxZ, other.maxZ);
		}

		private static double clamp(double value) {
			if (!Double.isFinite(value)) {
				return 0.0;
			}
			return Math.max(0.0, Math.min(1.0, value));
		}
	}
}
