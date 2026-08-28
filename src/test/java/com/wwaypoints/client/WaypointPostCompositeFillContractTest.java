package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class WaypointPostCompositeFillContractTest {
	private static final Path HELPER =
		Path.of("src/client/java/com/wwaypoints/client/WaypointPostCompositeFillRenderer.java");
	private static final Path WORLD_RENDERER =
		Path.of("src/client/java/com/wwaypoints/client/WaypointWorldRenderer.java");
	private static final Path BOX_DRAWING =
		Path.of("src/client/java/com/wwaypoints/client/WaypointBoxDrawing.java");
	private static final Path BLOCK_MODEL_GEOMETRY =
		Path.of("src/client/java/com/wwaypoints/client/BlockModelHighlightGeometry.java");
	private static final Path BLOCK_MODEL_SHAPE_CACHE =
		Path.of("src/client/java/com/wwaypoints/client/BlockModelHighlightShapeCache.java");
	private static final Path CLUMP_CUBE_GEOMETRY =
		Path.of("src/client/java/com/wwaypoints/client/ClumpCubeHighlightGeometry.java");
	private static final Path MIXIN =
		Path.of("src/client/java/com/wwaypoints/client/mixin/GameRendererPostCompositeFillMixin.java");

	@Test
	void postCompositePipelinePreservesVertexAlphaAndWorldDepthOutsideIrisPrograms() throws IOException {
		String source = Files.readString(HELPER);
		String pipeline = methodBody(source, "static RenderType renderType(boolean doubleSided)");

		assertTrue(pipeline.contains(".withVertexShader(\"core/position_color\")"));
		assertTrue(pipeline.contains(".withFragmentShader(\"core/position_color\")"));
		assertTrue(pipeline.contains(".withBlend(BlendFunction.TRANSLUCENT)"));
		assertTrue(pipeline.contains(".withCull(!doubleSided)"));
		assertTrue(
			pipeline.contains(
				".with" + "DepthTest" + "Function(" + "DepthTest" + "Function." + "LEQUAL_DEPTH_TEST)"
			)
				|| pipeline.contains(".withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)")
		);
		assertTrue(pipeline.contains(".withDepthBias(-1.0F, -1.0F)"));
		assertTrue(pipeline.contains(".withDepthWrite(false)"));
		assertTrue(pipeline.contains(".setOutputTarget(OutputTarget.MAIN_TARGET)"));
		assertTrue(pipeline.contains(".setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)"));
		assertFalse(pipeline.contains("tryAssignIrisProgram"));
	}

	@Test
	void cameraInsideRenderedVolumeUsesOnlyTheDoubleSidedFallback() throws IOException {
		String renderer = Files.readString(WORLD_RENDERER);
		String geometry = Files.readString(BLOCK_MODEL_SHAPE_CACHE);

		assertTrue(renderer.contains("filledRenderType(throughWalls, pass, cameraInside)"));
		assertTrue(renderer.contains("BlockModelHighlightGeometry.containsPointOrFallback"));
		assertTrue(renderer.contains("BlockModelHighlightGeometry.containsPoint(modelPositions"));
		assertTrue(renderer.contains("containsExpandedBlock(cubePositions, cameraPos)"));
		assertTrue(renderer.contains("containsExpandedBlock(positions, cameraPos)"));
		assertTrue(geometry.contains("localX >= box.minX - expand && localX <= box.maxX + expand"));
		assertTrue(geometry.contains("localY >= box.minY - expand && localY <= box.maxY + expand"));
		assertTrue(geometry.contains("localZ >= box.minZ - expand && localZ <= box.maxZ + expand"));
	}

	@Test
	void fillGeometryUsesOutwardWindingForPostCompositeBackFaceCulling() throws IOException {
		assertOutwardQuadEmission(methodBody(Files.readString(BOX_DRAWING), "static void quad("));
		assertOutwardQuadEmission(methodBody(Files.readString(BLOCK_MODEL_GEOMETRY), "private static void vertexQuad("));
		assertOutwardQuadEmission(methodBody(Files.readString(CLUMP_CUBE_GEOMETRY), "private static void quad("));
	}

	@Test
	void fillRunsAfterShaderCompositeAndBeforeMinecraftClearsWorldDepth() throws IOException {
		String helper = Files.readString(HELPER);
		String renderer = Files.readString(WORLD_RENDERER);
		String mixin = Files.readString(MIXIN);

		assertTrue(helper.contains("capturedFrameReady = true"));
		assertTrue(helper.contains("modelViewStack.set(modelView)"));
		assertTrue(helper.contains("capturedProjection = RenderSystem.getProjectionMatrixBuffer()"));
		assertTrue(helper.contains("capturedProjectionType = RenderSystem.getProjectionType()"));
		assertTrue(helper.contains("RenderSystem.setProjectionMatrix(projection, projectionType)"));
		assertTrue(helper.contains("RenderSystem.setProjectionMatrix(priorProjection, priorProjectionType)"));
		assertTrue(helper.contains("WaypointWorldRenderer.renderPostCompositeFills"));
		assertTrue(renderer.contains("BlockRenderPass.POST_COMPOSITE_FILLS"));
		assertTrue(renderer.contains("WaypointPostCompositeFillRenderer.captureFrame()"));
		assertTrue(mixin.contains("method = \"renderLevel\""));
		assertTrue(mixin.contains("CommandEncoder;clearDepthTexture"));
		assertFalse(mixin.contains("boolean renderLevel"));
		assertTrue(mixin.contains("WaypointWorldRenderer.renderAfterShaderComposite()"));
	}

	private static void assertOutwardQuadEmission(String source) {
		String vertexPrefix = source.contains("CompatVertex.positionColor(consumer, pose,")
			? "CompatVertex.positionColor(consumer, pose, "
			: "consumer.addVertex(pose, ";
		int first = source.indexOf(vertexPrefix + "x1, y1, z1");
		int fourth = source.indexOf(vertexPrefix + "x4, y4, z4", first + 1);
		int third = source.indexOf(vertexPrefix + "x3, y3, z3", fourth + 1);
		int second = source.indexOf(vertexPrefix + "x2, y2, z2", third + 1);
		assertTrue(first >= 0);
		assertTrue(fourth > first);
		assertTrue(third > fourth);
		assertTrue(second > third);
	}

	private static String methodBody(String source, String signature) {
		int start = source.indexOf(signature);
		assertTrue(start >= 0, signature);
		int next = source.indexOf("\n\tprivate static ", start + signature.length());
		return source.substring(start, next >= 0 ? next : source.length());
	}
}
