package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Guards the version boundary where native feature submission stopped being immediate. */
final class WorldRenderSubmissionContractTest {
	@Test
	void draws262HighlightsAfterWaterWithoutSubmittingThemALateFrame() throws IOException {
		String source = Files.readString(Path.of("src/client/java/com/wwaypoints/client/MultiBufferSource.java"));
		assertTrue(source.contains("submit.order(0) instanceof SubmitNodeCollection"));
		assertTrue(source.contains("WaypointLateWorldRenderer.submit(type, vertices)"),
			"Default world phases precede translucent backgrounds and lose highlight color");
		assertTrue(source.contains("submit.submitCustomGeometry(matrices, type, geometry)"),
			"Keep custom collector implementations compatible");
		String pipelines = Files.readString(Path.of("src/client/java/com/wwaypoints/client/WaypointBlockRenderTypes.java"));
		assertTrue(pipelines.contains(".withDepthWrite(false)"), "Highlights must not occlude later world geometry");
		assertTrue(pipelines.contains("RenderPipelineBuilderCompat.visibleDe" + "pthTestFunction()"),
			"Drawing after water must retain opaque-block occlusion");
	}

	@Test
	void drawsAfterCloudsBeforeVanillaClearsWorldDepth() throws IOException {
		String mixin = Files.readString(Path.of("src/client/java/com/wwaypoints/client/mixin/LevelRendererLateWaypointMixin.java"));
		assertTrue(mixin.contains("method = \"addAlwaysOnTopPass\", at = @At(\"HEAD\")"));
		assertTrue(mixin.contains("WaypointLateWorldRenderer.beginFrame()"));
		assertTrue(mixin.contains("WaypointLateWorldRenderer.close()"));
		String renderer = Files.readString(Path.of("src/client/java/com/wwaypoints/client/WaypointLateWorldRenderer.java"));
		assertTrue(renderer.contains("pass.readsAndWrites(targets.main)"), "The frame graph must retain and order the overlay");
		assertFalse(renderer.contains("clearDepthTexture"), "Opaque-block depth must survive the overlay");
		assertTrue(renderer.contains("type.prepare()"), "Preserve native pipelines and this frame's world transform");
		assertTrue(renderer.contains("buffer.endFrame()") && renderer.contains("buffer.endDraw()"));
		String descriptor = Files.readString(Path.of("build.mixin-resources.gradle.kts"));
		assertTrue(descriptor.contains("mixins += \"LevelRendererLateWaypointMixin\""));
	}

	@Test
	void submitsQueuedGeometryBeforeFramePreparation() throws IOException {
		String source = Files.readString(Path.of("src/client/java/com/wwaypoints/render/WaypointRenderCallbacks.java"));
		int start = source.indexOf("else if >=26.2 && fabric {");
		int end = source.indexOf("else if >=26.1 && fabric {", start);
		assertTrue(start >= 0 && end > start, "Keep the 26.2+ submission lifecycle version-scoped");
		String branch = source.substring(start, end);
		// Split the name so Stonecutter does not rewrite this raw-source assertion.
		assertTrue(branch.contains("World" + "RenderEvents.COLLECT_SUBMITS.register(WaypointWorldRenderer::renderAfterEntities)"));
		assertFalse(branch.contains("AFTER_TRANSLUCENT_FEATURES"),
			"Late geometry retains the previous camera origin and drifts/flickers during movement");
		assertTrue(branch.contains("BEFORE_BLOCK_OUTLINE.register"), "Preserve vanilla outline suppression");
	}

	@Test
	void keepsEarlierVersionsOnTheirExistingDrawCallback() throws IOException {
		String source = Files.readString(Path.of("src/client/java/com/wwaypoints/render/WaypointRenderCallbacks.java"));
		int start = source.indexOf("else if >=26.1 && fabric {");
		int end = source.indexOf("else if >=1.21.10 && fabric {", start);
		assertTrue(start >= 0 && end > start);
		assertTrue(source.substring(start, end).contains(
			"World" + "RenderEvents.AFTER_TRANSLUCENT_FEATURES.register(WaypointWorldRenderer::renderAfterEntities)"));
	}
}
