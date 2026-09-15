package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Adapts the VertexConsumer fluent API renamed in Minecraft 1.21. */
final class CompatVertex {
	private CompatVertex() {
	}

	static VertexConsumer positionColor(
		VertexConsumer consumer,
		PoseStack.Pose pose,
		float x,
		float y,
		float z,
		int r,
		int g,
		int b,
		int a
	) {
		//? if >=1.21 {
		return consumer.addVertex(pose, x, y, z).setColor(r, g, b, a);
		//?} else {
		/*VertexConsumer vertex = consumer.vertex(pose.pose(), x, y, z).color(r, g, b, a);
		vertex.endVertex();
		return vertex;
		*///?}
	}

	static VertexConsumer lineVertex(
		VertexConsumer consumer,
		PoseStack.Pose pose,
		float x,
		float y,
		float z,
		int r,
		int g,
		int b,
		int a,
		float normalX,
		float normalY,
		float normalZ
	) {
		//? if >=1.21 {
		return consumer.addVertex(pose, x, y, z).setColor(r, g, b, a)
			.setNormal(pose, normalX, normalY, normalZ);
		//?} else {
		/*VertexConsumer vertex = consumer.vertex(pose.pose(), x, y, z).color(r, g, b, a)
			//? if >=1.20.5
			.normal(pose, normalX, normalY, normalZ);
			//? if <1.20.5
			//.normal(pose.normal(), normalX, normalY, normalZ);
		vertex.endVertex();
		return vertex;
		*///?}
	}
}
