package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Primitive vertex emission shared by waypoint highlight renderers. */
final class WaypointBoxDrawing {
	private WaypointBoxDrawing() {
	}

	static void drawLineBox(PoseStack matrices, VertexConsumer consumer, AABB box, int rgb, int alpha, float lineWidth) {
		PoseStack.Pose pose = matrices.last();
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		float x0 = (float) box.minX;
		float y0 = (float) box.minY;
		float z0 = (float) box.minZ;
		float x1 = (float) box.maxX;
		float y1 = (float) box.maxY;
		float z1 = (float) box.maxZ;

		line(pose, consumer, x0, y0, z0, x1, y0, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y0, z0, x1, y0, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y0, z1, x0, y0, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x0, y0, z1, x0, y0, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x0, y1, z0, x1, y1, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y1, z0, x1, y1, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y1, z1, x0, y1, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x0, y1, z1, x0, y1, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x0, y0, z0, x0, y1, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y0, z0, x1, y1, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y0, z1, x1, y1, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x0, y0, z1, x0, y1, z1, r, g, b, alpha, lineWidth);
	}

	static void line(
		PoseStack.Pose pose, VertexConsumer consumer,
		float x1, float y1, float z1, float x2, float y2, float z2,
		int r, int g, int b, int a, float lineWidth
	) {
		float dx = x2 - x1;
		float dy = y2 - y1;
		float dz = z2 - z1;
		float lenSq = dx * dx + dy * dy + dz * dz;
		float invLen = lenSq > 0.0f ? Mth.invSqrt(lenSq) : 1.0f;
		VertexConsumer first = CompatVertex.lineVertex(
			consumer, pose, x1, y1, z1, r, g, b, a, dx * invLen, dy * invLen, dz * invLen
		);
		// Line width is a required per-vertex element starting in 1.21.11. It must
		// be written before addVertex starts the next vertex and finalizes this one.
		//? if >=1.21.11 {
		/*first.setLineWidth(lineWidth);
		*///?}
		VertexConsumer second = CompatVertex.lineVertex(
			consumer, pose, x2, y2, z2, r, g, b, a, dx * invLen, dy * invLen, dz * invLen
		);
		//? if >=1.21.11 {
		/*second.setLineWidth(lineWidth);
		*///?}
	}

	static void drawFilledBox(PoseStack matrices, VertexConsumer consumer, AABB box, int rgb, int alpha) {
		PoseStack.Pose pose = matrices.last();
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		float x0 = (float) box.minX;
		float y0 = (float) box.minY;
		float z0 = (float) box.minZ;
		float x1 = (float) box.maxX;
		float y1 = (float) box.maxY;
		float z1 = (float) box.maxZ;

		quad(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, alpha);
		quad(pose, consumer, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, r, g, b, alpha);
		quad(pose, consumer, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, r, g, b, alpha);
		quad(pose, consumer, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, alpha);
		quad(pose, consumer, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, r, g, b, alpha);
		quad(pose, consumer, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, alpha);
	}

	static void quad(
		PoseStack.Pose pose, VertexConsumer consumer,
		float x1, float y1, float z1, float x2, float y2, float z2,
		float x3, float y3, float z3, float x4, float y4, float z4,
		int r, int g, int b, int a
	) {
		CompatVertex.positionColor(consumer, pose, x1, y1, z1, r, g, b, a);
		CompatVertex.positionColor(consumer, pose, x4, y4, z4, r, g, b, a);
		CompatVertex.positionColor(consumer, pose, x3, y3, z3, r, g, b, a);
		CompatVertex.positionColor(consumer, pose, x2, y2, z2, r, g, b, a);
	}
}
