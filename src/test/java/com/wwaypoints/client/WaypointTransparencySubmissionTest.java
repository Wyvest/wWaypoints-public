//? if >=26.3 {
/*package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WaypointTransparencySubmissionTest {

	@Test
	void depthFillUsesRegularBlendingWithImprovedTransparency() throws ReflectiveOperationException {
		assertSubmission("depth_filled", DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS, true);
	}

	@Test
	void depthOutlineUsesRegularBlendingWithImprovedTransparency() throws ReflectiveOperationException {
		assertSubmission("depth_lines", DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, PrimitiveTopology.LINES, true);
	}

	@Test
	void classicTransparencyKeepsBothHighlightTypesInTheTranslucentPhase() throws ReflectiveOperationException {
		assertSubmission("depth_filled", DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS, false);
		assertSubmission("depth_lines", DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, PrimitiveTopology.LINES, false);
	}

	private static void assertSubmission(String name, VertexFormat format, PrimitiveTopology topology,
			boolean improvedTransparency) throws ReflectiveOperationException {
		var pipeline = RenderPipelineBuilderCompat.builder()
			.withLocation("wwaypoints/test/" + name)
			.withVertexShader("core/position_color")
			.withFragmentShader("core/position_color")
			.withBlend(BlendFunction.TRANSLUCENT)
			.withVertexFormat(format, topology)
			.build();
		var setup = RenderSetup.builder(pipeline).withForcedSolidModelPhase().createRenderSetup();
		// Plain JUnit has no loader to transform RenderTypeInvoker.
		Method create = RenderType.class.getDeclaredMethod("create", String.class, RenderSetup.class);
		create.setAccessible(true);
		RenderType type = (RenderType) create.invoke(null, "wwaypoints_" + name, setup);
		assertTrue(type.hasBlending());

		SubmitNodeStorage storage = new SubmitNodeStorage();
		storage.setUseImprovedTransparency(improvedTransparency);
		MultiBufferSource.BufferSource source = new MultiBufferSource.BufferSource(storage);
		source.getBuffer(type).addVertex(0, 0, 0);
		source.flushAll();

		SubmitNodeCollection collection = storage.order(0);
		assertTrue(collection.oitTranslucent.isEmpty(), "A waypoint highlight has no OIT pipelines");
		if (improvedTransparency) {
			assertFalse(collection.solid.isEmpty(), "Keep drawing the waypoint highlight");
		} else {
			assertTrue(collection.solid.isEmpty());
			assertFalse(collection.translucentCustomGeometry.isEmpty());
		}
	}
}
*///?}
