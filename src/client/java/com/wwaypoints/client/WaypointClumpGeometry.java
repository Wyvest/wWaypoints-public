package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Builds merged exterior faces and silhouette edges for full-cube waypoint clumps. */
final class WaypointClumpGeometry {
	private WaypointClumpGeometry() {
	}

	static void renderFill(
		PoseStack.Pose pose, VertexConsumer consumer, Set<BlockPos> positions,
		Vec3 cameraPos, double expand, int rgb, int alpha
	) {
		Map<FaceKey, Set<Long>> exposedFaces = new HashMap<>();
		for (BlockPos pos : positions) {
			if (!positions.contains(pos.north())) addFilledFaceCell(exposedFaces, pos, Dir.NORTH);
			if (!positions.contains(pos.south())) addFilledFaceCell(exposedFaces, pos, Dir.SOUTH);
			if (!positions.contains(pos.west())) addFilledFaceCell(exposedFaces, pos, Dir.WEST);
			if (!positions.contains(pos.east())) addFilledFaceCell(exposedFaces, pos, Dir.EAST);
			if (!positions.contains(pos.below())) addFilledFaceCell(exposedFaces, pos, Dir.DOWN);
			if (!positions.contains(pos.above())) addFilledFaceCell(exposedFaces, pos, Dir.UP);
		}
		drawMergedFilledFaces(pose, consumer, exposedFaces, cameraPos, expand, rgb, alpha);
	}

	static void renderOutline(
		PoseStack.Pose pose, VertexConsumer consumer, Set<BlockPos> positions,
		Vec3 cameraPos, double expand, int rgb, int alpha, float lineWidth
	) {
		Map<EdgeKey, EnumSet<Dir>> edges = new HashMap<>();
		for (BlockPos pos : positions) {
			if (!positions.contains(pos.north())) addFaceEdges(pos, Dir.NORTH, edges);
			if (!positions.contains(pos.south())) addFaceEdges(pos, Dir.SOUTH, edges);
			if (!positions.contains(pos.west())) addFaceEdges(pos, Dir.WEST, edges);
			if (!positions.contains(pos.east())) addFaceEdges(pos, Dir.EAST, edges);
			if (!positions.contains(pos.below())) addFaceEdges(pos, Dir.DOWN, edges);
			if (!positions.contains(pos.above())) addFaceEdges(pos, Dir.UP, edges);
		}

		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		for (Map.Entry<EdgeKey, EnumSet<Dir>> entry : edges.entrySet()) {
			EnumSet<Dir> dirs = entry.getValue();
			if (dirs.size() < 2) continue;

			double offX = 0;
			double offY = 0;
			double offZ = 0;
			for (Dir dir : dirs) {
				offX += dir.dx * expand;
				offY += dir.dy * expand;
				offZ += dir.dz * expand;
			}

			Corner a = entry.getKey().a;
			Corner z = entry.getKey().b;
			WaypointBoxDrawing.line(pose, consumer,
				(float) (a.x + offX - cameraPos.x), (float) (a.y + offY - cameraPos.y), (float) (a.z + offZ - cameraPos.z),
				(float) (z.x + offX - cameraPos.x), (float) (z.y + offY - cameraPos.y), (float) (z.z + offZ - cameraPos.z),
				r, g, b, alpha, lineWidth);
		}
	}

	private static void addFilledFaceCell(Map<FaceKey, Set<Long>> faces, BlockPos pos, Dir dir) {
		int plane;
		int u;
		int v;
		switch (dir) {
			case NORTH -> { plane = pos.getZ(); u = pos.getX(); v = pos.getY(); }
			case SOUTH -> { plane = pos.getZ() + 1; u = pos.getX(); v = pos.getY(); }
			case WEST -> { plane = pos.getX(); u = pos.getZ(); v = pos.getY(); }
			case EAST -> { plane = pos.getX() + 1; u = pos.getZ(); v = pos.getY(); }
			case DOWN -> { plane = pos.getY(); u = pos.getX(); v = pos.getZ(); }
			case UP -> { plane = pos.getY() + 1; u = pos.getX(); v = pos.getZ(); }
			default -> { return; }
		}
		faces.computeIfAbsent(new FaceKey(dir, plane), key -> new HashSet<>()).add(packCell(u, v));
	}

	private static void drawMergedFilledFaces(
		PoseStack.Pose pose, VertexConsumer consumer, Map<FaceKey, Set<Long>> faces,
		Vec3 cameraPos, double expand, int rgb, int alpha
	) {
		for (Map.Entry<FaceKey, Set<Long>> entry : faces.entrySet()) {
			Set<Long> remaining = entry.getValue();
			while (!remaining.isEmpty()) {
				long first = remaining.iterator().next();
				int u0 = unpackU(first);
				int v0 = unpackV(first);
				int width = 1;
				while (remaining.contains(packCell(u0 + width, v0))) width++;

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
					for (int u = u0; u < u0 + width; u++) remaining.remove(packCell(u, v));
				}
				drawFilledFaceRect(pose, consumer, entry.getKey(), u0, v0, u0 + width, v0 + height,
					cameraPos, expand, rgb, alpha);
			}
		}
	}

	private static void drawFilledFaceRect(
		PoseStack.Pose pose, VertexConsumer consumer, FaceKey key,
		int u0, int v0, int u1, int v1, Vec3 cameraPos, double expand, int rgb, int alpha
	) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		float off = (float) expand;
		float x0, y0, z0, x1, y1, z1;
		switch (key.dir()) {
			case NORTH -> {
				x0 = (float) (u0 - cameraPos.x); x1 = (float) (u1 - cameraPos.x);
				y0 = (float) (v0 - cameraPos.y); y1 = (float) (v1 - cameraPos.y);
				z0 = z1 = (float) (key.plane() - cameraPos.z) - off;
				WaypointBoxDrawing.quad(pose, consumer, x0,y0,z0, x1,y0,z0, x1,y1,z0, x0,y1,z0, r,g,b,alpha);
			}
			case SOUTH -> {
				x0 = (float) (u0 - cameraPos.x); x1 = (float) (u1 - cameraPos.x);
				y0 = (float) (v0 - cameraPos.y); y1 = (float) (v1 - cameraPos.y);
				z0 = z1 = (float) (key.plane() - cameraPos.z) + off;
				WaypointBoxDrawing.quad(pose, consumer, x0,y0,z0, x0,y1,z0, x1,y1,z0, x1,y0,z0, r,g,b,alpha);
			}
			case WEST -> {
				x0 = x1 = (float) (key.plane() - cameraPos.x) - off;
				y0 = (float) (v0 - cameraPos.y); y1 = (float) (v1 - cameraPos.y);
				z0 = (float) (u0 - cameraPos.z); z1 = (float) (u1 - cameraPos.z);
				WaypointBoxDrawing.quad(pose, consumer, x0,y0,z0, x0,y1,z0, x0,y1,z1, x0,y0,z1, r,g,b,alpha);
			}
			case EAST -> {
				x0 = x1 = (float) (key.plane() - cameraPos.x) + off;
				y0 = (float) (v0 - cameraPos.y); y1 = (float) (v1 - cameraPos.y);
				z0 = (float) (u0 - cameraPos.z); z1 = (float) (u1 - cameraPos.z);
				WaypointBoxDrawing.quad(pose, consumer, x0,y0,z0, x0,y0,z1, x0,y1,z1, x0,y1,z0, r,g,b,alpha);
			}
			case DOWN -> {
				x0 = (float) (u0 - cameraPos.x); x1 = (float) (u1 - cameraPos.x);
				y0 = y1 = (float) (key.plane() - cameraPos.y) - off;
				z0 = (float) (v0 - cameraPos.z); z1 = (float) (v1 - cameraPos.z);
				WaypointBoxDrawing.quad(pose, consumer, x0,y0,z0, x0,y0,z1, x1,y0,z1, x1,y0,z0, r,g,b,alpha);
			}
			case UP -> {
				x0 = (float) (u0 - cameraPos.x); x1 = (float) (u1 - cameraPos.x);
				y0 = y1 = (float) (key.plane() - cameraPos.y) + off;
				z0 = (float) (v0 - cameraPos.z); z1 = (float) (v1 - cameraPos.z);
				WaypointBoxDrawing.quad(pose, consumer, x0,y0,z0, x1,y0,z0, x1,y0,z1, x0,y0,z1, r,g,b,alpha);
			}
		}
	}

	private static void addFaceEdges(BlockPos pos, Dir dir, Map<EdgeKey, EnumSet<Dir>> edges) {
		int x0 = pos.getX(), y0 = pos.getY(), z0 = pos.getZ();
		int x1 = x0 + 1, y1 = y0 + 1, z1 = z0 + 1;
		Corner c1, c2, c3, c4;
		switch (dir) {
			case NORTH -> { c1=new Corner(x0,y0,z0); c2=new Corner(x1,y0,z0); c3=new Corner(x1,y1,z0); c4=new Corner(x0,y1,z0); }
			case SOUTH -> { c1=new Corner(x0,y0,z1); c2=new Corner(x1,y0,z1); c3=new Corner(x1,y1,z1); c4=new Corner(x0,y1,z1); }
			case WEST -> { c1=new Corner(x0,y0,z0); c2=new Corner(x0,y0,z1); c3=new Corner(x0,y1,z1); c4=new Corner(x0,y1,z0); }
			case EAST -> { c1=new Corner(x1,y0,z0); c2=new Corner(x1,y0,z1); c3=new Corner(x1,y1,z1); c4=new Corner(x1,y1,z0); }
			case DOWN -> { c1=new Corner(x0,y0,z0); c2=new Corner(x1,y0,z0); c3=new Corner(x1,y0,z1); c4=new Corner(x0,y0,z1); }
			case UP -> { c1=new Corner(x0,y1,z0); c2=new Corner(x1,y1,z0); c3=new Corner(x1,y1,z1); c4=new Corner(x0,y1,z1); }
			default -> { return; }
		}
		addEdge(edges,c1,c2,dir); addEdge(edges,c2,c3,dir); addEdge(edges,c3,c4,dir); addEdge(edges,c4,c1,dir);
	}

	private static void addEdge(Map<EdgeKey, EnumSet<Dir>> edges, Corner a, Corner b, Dir dir) {
		Corner first = a, second = b;
		if (compareCorner(first, second) > 0) {
			Corner swap = first; first = second; second = swap;
		}
		edges.computeIfAbsent(new EdgeKey(first, second), key -> EnumSet.noneOf(Dir.class)).add(dir);
	}

	private static int compareCorner(Corner a, Corner b) {
		if (a.x != b.x) return Integer.compare(a.x, b.x);
		if (a.y != b.y) return Integer.compare(a.y, b.y);
		return Integer.compare(a.z, b.z);
	}

	private static long packCell(int u, int v) { return ((long) u << 32) ^ (v & 0xffffffffL); }
	private static int unpackU(long packed) { return (int) (packed >> 32); }
	private static int unpackV(long packed) { return (int) packed; }

	private enum Dir {
		NORTH(0,0,-1), SOUTH(0,0,1), WEST(-1,0,0), EAST(1,0,0), DOWN(0,-1,0), UP(0,1,0);
		final int dx, dy, dz;
		Dir(int dx, int dy, int dz) { this.dx=dx; this.dy=dy; this.dz=dz; }
	}

	private record Corner(int x, int y, int z) {}
	private record EdgeKey(Corner a, Corner b) {}
	private record FaceKey(Dir dir, int plane) {}
}
