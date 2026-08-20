package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

final class ClumpCubeHighlightGeometry {
	private ClumpCubeHighlightGeometry() {
	}

	static Set<BlockPos> cubePositions(Set<BlockPos> positions) {
		Set<BlockPos> cubes = new HashSet<>();
		for (BlockPos pos : positions) {
			if (!BlockModelHighlightGeometry.hasModelShape(pos) || BlockModelHighlightGeometry.isFullCubeShape(pos)) {
				cubes.add(pos);
			}
		}
		return cubes;
	}

	static Set<BlockPos> modelPositions(Set<BlockPos> positions, Set<BlockPos> cubePositions) {
		Set<BlockPos> models = new HashSet<>(positions);
		models.removeAll(cubePositions);
		return models;
	}

	static void renderFill(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		Set<BlockPos> occupiedPositions,
		Set<BlockPos> cubePositions,
		Vec3 cameraPos,
		double expand,
		int rgb,
		int alpha
	) {
		if (alpha <= 0 || cubePositions.isEmpty()) {
			return;
		}
		Map<FaceKey, Set<Long>> exposedFaces = new HashMap<>();
		for (BlockPos pos : cubePositions) {
			for (Dir dir : Dir.values()) {
				if (!faceCovered(occupiedPositions, cubePositions, pos, dir)) {
					addFaceCell(exposedFaces, pos, dir);
				}
			}
		}
		drawMergedFaces(pose, consumer, exposedFaces, cameraPos, expand, rgb, alpha);
	}

	static void renderOutline(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		Set<BlockPos> occupiedPositions,
		Set<BlockPos> cubePositions,
		Vec3 cameraPos,
		double expand,
		int rgb,
		int alpha,
		float lineWidth
	) {
		if (cubePositions.isEmpty()) {
			return;
		}
		Map<EdgeKey, EnumSet<Dir>> edges = new HashMap<>();
		for (BlockPos pos : cubePositions) {
			for (Dir dir : Dir.values()) {
				if (!faceCovered(occupiedPositions, cubePositions, pos, dir)) {
					addFaceEdges(pos, dir, edges);
				}
			}
		}

		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		for (Map.Entry<EdgeKey, EnumSet<Dir>> entry : edges.entrySet()) {
			EnumSet<Dir> dirs = entry.getValue();
			if (dirs.size() < 2) {
				continue;
			}

			double offX = 0;
			double offY = 0;
			double offZ = 0;
			for (Dir dir : dirs) {
				offX += dir.dx * expand;
				offY += dir.dy * expand;
				offZ += dir.dz * expand;
			}

			Corner a = entry.getKey().a;
			Corner c = entry.getKey().b;
			WaypointWorldRenderer.line(pose, consumer,
				(float) (a.x + offX - cameraPos.x),
				(float) (a.y + offY - cameraPos.y),
				(float) (a.z + offZ - cameraPos.z),
				(float) (c.x + offX - cameraPos.x),
				(float) (c.y + offY - cameraPos.y),
				(float) (c.z + offZ - cameraPos.z),
				r, g, b, alpha, lineWidth);
		}
	}

	private static boolean faceCovered(Set<BlockPos> occupiedPositions, Set<BlockPos> cubePositions, BlockPos pos, Dir dir) {
		BlockPos neighbor = pos.offset(dir.dx, dir.dy, dir.dz);
		if (!occupiedPositions.contains(neighbor)) {
			return false;
		}
		if (cubePositions.contains(neighbor)) {
			return true;
		}
		return BlockModelHighlightGeometry.neighborCoversFullFace(pos, occupiedPositions, dir.minecraftDirection);
	}

	private enum Dir {
		NORTH(0, 0, -1, Direction.NORTH),
		SOUTH(0, 0, 1, Direction.SOUTH),
		WEST(-1, 0, 0, Direction.WEST),
		EAST(1, 0, 0, Direction.EAST),
		DOWN(0, -1, 0, Direction.DOWN),
		UP(0, 1, 0, Direction.UP);

		final int dx;
		final int dy;
		final int dz;
		final Direction minecraftDirection;

		Dir(int dx, int dy, int dz, Direction minecraftDirection) {
			this.dx = dx;
			this.dy = dy;
			this.dz = dz;
			this.minecraftDirection = minecraftDirection;
		}
	}

	private record Corner(int x, int y, int z) {}

	private record EdgeKey(Corner a, Corner b) {}

	private record FaceKey(Dir dir, int plane) {}

	private static void addFaceCell(Map<FaceKey, Set<Long>> faces, BlockPos pos, Dir dir) {
		int plane = 0;
		int u = 0;
		int v = 0;
		switch (dir) {
			case NORTH -> {
				plane = pos.getZ();
				u = pos.getX();
				v = pos.getY();
			}
			case SOUTH -> {
				plane = pos.getZ() + 1;
				u = pos.getX();
				v = pos.getY();
			}
			case WEST -> {
				plane = pos.getX();
				u = pos.getZ();
				v = pos.getY();
			}
			case EAST -> {
				plane = pos.getX() + 1;
				u = pos.getZ();
				v = pos.getY();
			}
			case DOWN -> {
				plane = pos.getY();
				u = pos.getX();
				v = pos.getZ();
			}
			case UP -> {
				plane = pos.getY() + 1;
				u = pos.getX();
				v = pos.getZ();
			}
		}
		faces.computeIfAbsent(new FaceKey(dir, plane), k -> new HashSet<>()).add(packCell(u, v));
	}

	private static void drawMergedFaces(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		Map<FaceKey, Set<Long>> faces,
		Vec3 cameraPos,
		double expand,
		int rgb,
		int alpha
	) {
		for (Map.Entry<FaceKey, Set<Long>> entry : faces.entrySet()) {
			Set<Long> remaining = entry.getValue();
			while (!remaining.isEmpty()) {
				long first = remaining.iterator().next();
				int u0 = unpackU(first);
				int v0 = unpackV(first);
				int width = 1;
				while (remaining.contains(packCell(u0 + width, v0))) {
					width++;
				}

				int height = 1;
				boolean canGrow = true;
				while (canGrow) {
					for (int u = u0; u < u0 + width; u++) {
						if (!remaining.contains(packCell(u, v0 + height))) {
							canGrow = false;
							break;
						}
					}
					if (canGrow) height++;
				}

				for (int v = v0; v < v0 + height; v++) {
					for (int u = u0; u < u0 + width; u++) {
						remaining.remove(packCell(u, v));
					}
				}
				drawFaceRect(pose, consumer, entry.getKey(), u0, v0, u0 + width, v0 + height, cameraPos, expand, rgb, alpha);
			}
		}
	}

	private static long packCell(int u, int v) {
		return ((long) u << 32) ^ (v & 0xffffffffL);
	}

	private static int unpackU(long packed) {
		return (int) (packed >> 32);
	}

	private static int unpackV(long packed) {
		return (int) packed;
	}

	private static void drawFaceRect(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		FaceKey key,
		int u0,
		int v0,
		int u1,
		int v1,
		Vec3 cameraPos,
		double expand,
		int rgb,
		int alpha
	) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		float off = (float) expand;
		switch (key.dir()) {
			case NORTH -> drawNorthFace(pose, consumer, key.plane(), u0, v0, u1, v1, cameraPos, off, r, g, b, alpha);
			case SOUTH -> drawSouthFace(pose, consumer, key.plane(), u0, v0, u1, v1, cameraPos, off, r, g, b, alpha);
			case WEST -> drawWestFace(pose, consumer, key.plane(), u0, v0, u1, v1, cameraPos, off, r, g, b, alpha);
			case EAST -> drawEastFace(pose, consumer, key.plane(), u0, v0, u1, v1, cameraPos, off, r, g, b, alpha);
			case DOWN -> drawDownFace(pose, consumer, key.plane(), u0, v0, u1, v1, cameraPos, off, r, g, b, alpha);
			case UP -> drawUpFace(pose, consumer, key.plane(), u0, v0, u1, v1, cameraPos, off, r, g, b, alpha);
		}
	}

	private static void drawNorthFace(PoseStack.Pose pose, VertexConsumer consumer, int plane, int u0, int v0, int u1, int v1, Vec3 cameraPos, float off, int r, int g, int b, int alpha) {
		float z = (float) (plane - cameraPos.z) - off;
		quad(pose, consumer, x(u0, cameraPos), y(v0, cameraPos), z, x(u1, cameraPos), y(v0, cameraPos), z, x(u1, cameraPos), y(v1, cameraPos), z, x(u0, cameraPos), y(v1, cameraPos), z, r, g, b, alpha);
	}

	private static void drawSouthFace(PoseStack.Pose pose, VertexConsumer consumer, int plane, int u0, int v0, int u1, int v1, Vec3 cameraPos, float off, int r, int g, int b, int alpha) {
		float z = (float) (plane - cameraPos.z) + off;
		quad(pose, consumer, x(u0, cameraPos), y(v0, cameraPos), z, x(u0, cameraPos), y(v1, cameraPos), z, x(u1, cameraPos), y(v1, cameraPos), z, x(u1, cameraPos), y(v0, cameraPos), z, r, g, b, alpha);
	}

	private static void drawWestFace(PoseStack.Pose pose, VertexConsumer consumer, int plane, int u0, int v0, int u1, int v1, Vec3 cameraPos, float off, int r, int g, int b, int alpha) {
		float x = (float) (plane - cameraPos.x) - off;
		quad(pose, consumer, x, y(v0, cameraPos), z(u0, cameraPos), x, y(v1, cameraPos), z(u0, cameraPos), x, y(v1, cameraPos), z(u1, cameraPos), x, y(v0, cameraPos), z(u1, cameraPos), r, g, b, alpha);
	}

	private static void drawEastFace(PoseStack.Pose pose, VertexConsumer consumer, int plane, int u0, int v0, int u1, int v1, Vec3 cameraPos, float off, int r, int g, int b, int alpha) {
		float x = (float) (plane - cameraPos.x) + off;
		quad(pose, consumer, x, y(v0, cameraPos), z(u0, cameraPos), x, y(v0, cameraPos), z(u1, cameraPos), x, y(v1, cameraPos), z(u1, cameraPos), x, y(v1, cameraPos), z(u0, cameraPos), r, g, b, alpha);
	}

	private static void drawDownFace(PoseStack.Pose pose, VertexConsumer consumer, int plane, int u0, int v0, int u1, int v1, Vec3 cameraPos, float off, int r, int g, int b, int alpha) {
		float y = (float) (plane - cameraPos.y) - off;
		quad(pose, consumer, x(u0, cameraPos), y, z(v0, cameraPos), x(u0, cameraPos), y, z(v1, cameraPos), x(u1, cameraPos), y, z(v1, cameraPos), x(u1, cameraPos), y, z(v0, cameraPos), r, g, b, alpha);
	}

	private static void drawUpFace(PoseStack.Pose pose, VertexConsumer consumer, int plane, int u0, int v0, int u1, int v1, Vec3 cameraPos, float off, int r, int g, int b, int alpha) {
		float y = (float) (plane - cameraPos.y) + off;
		quad(pose, consumer, x(u0, cameraPos), y, z(v0, cameraPos), x(u1, cameraPos), y, z(v0, cameraPos), x(u1, cameraPos), y, z(v1, cameraPos), x(u0, cameraPos), y, z(v1, cameraPos), r, g, b, alpha);
	}

	private static float x(int coord, Vec3 cameraPos) {
		return (float) (coord - cameraPos.x);
	}

	private static float y(int coord, Vec3 cameraPos) {
		return (float) (coord - cameraPos.y);
	}

	private static float z(int coord, Vec3 cameraPos) {
		return (float) (coord - cameraPos.z);
	}

	private static void quad(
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
		int a
	) {
		CompatVertex.positionColor(consumer, pose, x1, y1, z1, r, g, b, a);
		CompatVertex.positionColor(consumer, pose, x4, y4, z4, r, g, b, a);
		CompatVertex.positionColor(consumer, pose, x3, y3, z3, r, g, b, a);
		CompatVertex.positionColor(consumer, pose, x2, y2, z2, r, g, b, a);
	}

	private static void addFaceEdges(BlockPos pos, Dir dir, Map<EdgeKey, EnumSet<Dir>> edges) {
		int x0 = pos.getX();
		int y0 = pos.getY();
		int z0 = pos.getZ();
		int x1 = x0 + 1;
		int y1 = y0 + 1;
		int z1 = z0 + 1;

		Corner c1 = null;
		Corner c2 = null;
		Corner c3 = null;
		Corner c4 = null;

		switch (dir) {
			case NORTH -> {
				c1 = new Corner(x0, y0, z0);
				c2 = new Corner(x1, y0, z0);
				c3 = new Corner(x1, y1, z0);
				c4 = new Corner(x0, y1, z0);
			}
			case SOUTH -> {
				c1 = new Corner(x0, y0, z1);
				c2 = new Corner(x1, y0, z1);
				c3 = new Corner(x1, y1, z1);
				c4 = new Corner(x0, y1, z1);
			}
			case WEST -> {
				c1 = new Corner(x0, y0, z0);
				c2 = new Corner(x0, y0, z1);
				c3 = new Corner(x0, y1, z1);
				c4 = new Corner(x0, y1, z0);
			}
			case EAST -> {
				c1 = new Corner(x1, y0, z0);
				c2 = new Corner(x1, y0, z1);
				c3 = new Corner(x1, y1, z1);
				c4 = new Corner(x1, y1, z0);
			}
			case DOWN -> {
				c1 = new Corner(x0, y0, z0);
				c2 = new Corner(x1, y0, z0);
				c3 = new Corner(x1, y0, z1);
				c4 = new Corner(x0, y0, z1);
			}
			case UP -> {
				c1 = new Corner(x0, y1, z0);
				c2 = new Corner(x1, y1, z0);
				c3 = new Corner(x1, y1, z1);
				c4 = new Corner(x0, y1, z1);
			}
		}
		addEdge(edges, c1, c2, dir);
		addEdge(edges, c2, c3, dir);
		addEdge(edges, c3, c4, dir);
		addEdge(edges, c4, c1, dir);
	}

	private static void addEdge(Map<EdgeKey, EnumSet<Dir>> edges, Corner a, Corner b, Dir dir) {
		EdgeKey key = compare(a, b) <= 0 ? new EdgeKey(a, b) : new EdgeKey(b, a);
		edges.computeIfAbsent(key, k -> EnumSet.noneOf(Dir.class)).add(dir);
	}

	private static int compare(Corner a, Corner b) {
		if (a.x != b.x) return Integer.compare(a.x, b.x);
		if (a.y != b.y) return Integer.compare(a.y, b.y);
		return Integer.compare(a.z, b.z);
	}
}
