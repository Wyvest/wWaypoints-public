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
