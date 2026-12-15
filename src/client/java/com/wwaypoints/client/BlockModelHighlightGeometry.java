package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BlockModelHighlightGeometry {
	private static final double EXPAND = BlockModelSurface.EXPAND;
	private static final Direction[] BOX_FACES = {
		Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP
	};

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
		return renderFillBoxes(matrices, consumer, pos, cameraPos, rgb, fillAlpha, clumpPositions, BlockModelRenderPass.boxes(shape));
	}

	static boolean renderFillBoxes(PoseStack matrices, VertexConsumer consumer, BlockPos pos, Vec3 cameraPos,
		int rgb, int fillAlpha, Set<BlockPos> clumpPositions, List<AABB> boxes) {
		if (boxes.isEmpty()) {
			return false;
		}
		if (BlockModelSurface.isStandaloneBox(boxes, clumpPositions)) {
			AABB box = boxes.get(0);
			for (Direction face : BOX_FACES) {
				quad(matrices.last(), consumer, face, pos, cameraPos, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
					(rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, fillAlpha);
			}
			return true;
		}
		PoseStack.Pose pose = matrices.last();
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		if (clumpPositions == null) {
			for (BlockModelSurface.Face face : BlockModelRenderPass.standaloneSurface(boxes).faces()) {
				quad(pose, consumer, face.direction(), pos, cameraPos,
					face.x0(), face.y0(), face.z0(), face.x1(), face.y1(), face.z1(), r, g, b, fillAlpha);
			}
		} else {
			// Adjacent clump members change the exposed faces. Stream them directly.
			BlockModelSurface.visitFaces(pos, boxes, clumpPositions, (direction, x0, y0, z0, x1, y1, z1) ->
				quad(pose, consumer, direction, pos, cameraPos, x0, y0, z0, x1, y1, z1, r, g, b, fillAlpha));
		}
		return true;
	}

	static boolean renderOutline(PoseStack matrices, VertexConsumer consumer, BlockPos pos, Vec3 cameraPos, int rgb, int alpha, float lineWidth) {
		return renderOutline(matrices, consumer, pos, cameraPos, rgb, alpha, lineWidth, null);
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

	/** Drop the previous world's live shapes without touching models stored on waypoints. */
	public static void releaseWorldShapes() {
		BlockModelHighlightShapeCache.releaseWorld();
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
		return renderOutlineBoxes(matrices, consumer, pos, cameraPos, rgb, alpha, lineWidth, clumpPositions, BlockModelRenderPass.boxes(shape));
	}

	static boolean renderOutlineBoxes(PoseStack matrices, VertexConsumer consumer, BlockPos pos, Vec3 cameraPos,
		int rgb, int alpha, float lineWidth, Set<BlockPos> clumpPositions, List<AABB> boxes) {
		if (boxes.isEmpty()) {
			return false;
		}
		if (BlockModelSurface.isStandaloneBox(boxes, clumpPositions)) {
			outlineBox(matrices.last(), consumer, boxes.get(0), pos, cameraPos, rgb, alpha, lineWidth);
			return true;
		}
		PoseStack.Pose pose = matrices.last();
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		BlockModelSurface surface = clumpPositions == null ? BlockModelRenderPass.standaloneSurface(boxes)
			: new BlockModelSurface(pos, boxes, clumpPositions);
		var outline = surface.outline();
		for (var edge : outline) {
			WaypointWorldRenderer.line(pose, consumer,
				coord(pos.getX(), edge.x0(), cameraPos.x), coord(pos.getY(), edge.y0(), cameraPos.y), coord(pos.getZ(), edge.z0(), cameraPos.z),
				coord(pos.getX(), edge.x1(), cameraPos.x), coord(pos.getY(), edge.y1(), cameraPos.y), coord(pos.getZ(), edge.z1(), cameraPos.z),
				r, g, b, alpha, lineWidth);
		}
		return outline.length != 0;
	}

	private static void outlineBox(PoseStack.Pose pose, VertexConsumer consumer, AABB box, BlockPos pos, Vec3 camera,
		int rgb, int alpha, float width) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		float x0 = coord(pos.getX(), box.minX, camera.x);
		float y0 = coord(pos.getY(), box.minY, camera.y);
		float z0 = coord(pos.getZ(), box.minZ, camera.z);
		float x1 = coord(pos.getX(), box.maxX, camera.x);
		float y1 = coord(pos.getY(), box.maxY, camera.y);
		float z1 = coord(pos.getZ(), box.maxZ, camera.z);
		// Each edge moves along its two face normals. Its endpoints stay at the model's exact extent.
		for (int side = 0; side < 2; side++) {
			float x = coord(pos.getX(), side == 0 ? box.minX - EXPAND : box.maxX + EXPAND, camera.x);
			float y = coord(pos.getY(), side == 0 ? box.minY - EXPAND : box.maxY + EXPAND, camera.y);
			for (int end = 0; end < 2; end++) {
				float otherY = coord(pos.getY(), end == 0 ? box.minY - EXPAND : box.maxY + EXPAND, camera.y);
				float z = coord(pos.getZ(), end == 0 ? box.minZ - EXPAND : box.maxZ + EXPAND, camera.z);
				WaypointWorldRenderer.line(pose, consumer, x0, y, z, x1, y, z, r, g, b, alpha, width);
				WaypointWorldRenderer.line(pose, consumer, x, y0, z, x, y1, z, r, g, b, alpha, width);
				WaypointWorldRenderer.line(pose, consumer, x, otherY, z0, x, otherY, z1, r, g, b, alpha, width);
			}
		}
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
}
