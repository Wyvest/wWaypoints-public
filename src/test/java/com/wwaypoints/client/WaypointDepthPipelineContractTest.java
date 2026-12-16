package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class WaypointDepthPipelineContractTest {
	private static final Path RENDER_TYPES =
		Path.of("src/client/java/com/wwaypoints/client/WaypointBlockRenderTypes.java");

	@Test
	void visibleWorldPipelinesFollowTheVersionDepthDirection() throws IOException {
		String renderTypes = Files.readString(RENDER_TYPES);
		String depthType = "DepthTest" + "Function";
		String visibleDepth = "visibleDepth" + "TestFunction";

		//? if >=26.4 {
		/*var nativeDepth = net.minecraft.client.renderer.pipeline.variant.LineRenderPipelineVariant.TRANSLUCENT
			.nonOitDepthStencilState();
		assertSame(nativeDepth.depthTest(), RenderPipelineBuilderCompat.visibleDepthTestFunction());
		assertEquals(nativeDepth.depthBiasScaleFactor(), 0.0F);
		var nativeBiasedDepth = net.minecraft.client.renderer.pipeline.variant.LineRenderPipelineVariant.SOLID_WITH_DEPTH_BIAS
			.nonOitDepthStencilState();
		assertEquals(nativeBiasedDepth.depthBiasScaleFactor(), RenderPipelineBuilderCompat.towardCameraDepthBias());
		assertEquals(nativeBiasedDepth.depthBiasConstant(), RenderPipelineBuilderCompat.towardCameraDepthBias());
		*///?} else if >=26.2 {
		/*var nativeDepth = net.minecraft.client.renderer.RenderPipelines.LINES_TRANSLUCENT
			.getDepthStencilState();
		assertSame(nativeDepth.depthTest(), RenderPipelineBuilderCompat.visibleDepthTestFunction());
		assertEquals(nativeDepth.depthBiasScaleFactor(), 0.0F);
		var nativeBiasedDepth = net.minecraft.client.renderer.RenderPipelines.LINES_DEPTH_BIAS
			.getDepthStencilState();
		assertEquals(nativeBiasedDepth.depthBiasScaleFactor(), RenderPipelineBuilderCompat.towardCameraDepthBias());
		assertEquals(nativeBiasedDepth.depthBiasConstant(), RenderPipelineBuilderCompat.towardCameraDepthBias());
		*///?} else if >=26.1 {
		/*assertSame(com.mojang.blaze3d.platform.CompareOp.LESS_THAN_OR_EQUAL,
			RenderPipelineBuilderCompat.visibleDepthTestFunction());
		assertEquals(-1.0F, RenderPipelineBuilderCompat.towardCameraDepthBias());
		*///?} else if >=1.21.5 {
		/*assertSame(com.mojang.blaze3d.platform.DepthTestFunction.LEQUAL_DEPTH_TEST,
			RenderPipelineBuilderCompat.visibleDepthTestFunction());
		assertEquals(-1.0F, RenderPipelineBuilderCompat.towardCameraDepthBias());
		*///?} else {
		assertTrue(true);
		//?}

		assertTrue(renderTypes.contains("createLines(\"depth_lines\", RenderPipelineBuilderCompat." + visibleDepth + "())"));
		assertTrue(renderTypes.contains("createLines(\"transparent_host_lines\", RenderPipelineBuilderCompat." + visibleDepth + "())"));
		assertTrue(renderTypes.contains(".with" + depthType + "(RenderPipelineBuilderCompat." + visibleDepth + "())"));
		assertFalse(renderTypes.contains("createLines(\"depth_lines\", " + depthType + ".LEQUAL_" + "DEPTH_TEST)"));
	}

	@Test
	void xrayOutlineStillBypassesDepthTesting() throws IOException {
		String renderTypes = Files.readString(RENDER_TYPES);
		assertTrue(renderTypes.contains("createLines(\"xray_lines\", " + "DepthTest" + "Function.NO_" + "DEPTH_TEST)"));
	}
}
