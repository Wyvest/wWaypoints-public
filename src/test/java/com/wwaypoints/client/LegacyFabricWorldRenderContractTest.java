package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class LegacyFabricWorldRenderContractTest {
	private static final Path CLIENT = Path.of("src/client/java/com/wwaypoints/render/WaypointRenderCallbacks.java");
	private static final Path RENDERER = Path.of("src/client/java/com/wwaypoints/client/WaypointWorldRenderer.java");

	@Test
	void legacyFabricTargetsRegisterAndImplementWorldRendering() throws IOException {
		String client = Files.readString(CLIENT);
		String renderer = Files.readString(RENDERER);

		assertTrue(client.contains("fabric && <1.21.9"));
		// Keep raw-source assertions outside Stonecutter's 26.x API-name replacements.
		assertTrue(client.contains("World" + "RenderEvents.LAST.register(WaypointWorldRenderer::renderLegacyFabric)"));
		assertTrue(renderer.contains("public static void renderLegacyFabric(World" + "RenderContext context)"));
		assertTrue(renderer.contains("PoseStack matrices = context.matrixStack()"));
		assertTrue(renderer.contains("renderDefault(matrices, consumers, true, null, manager, supplier, BlockRenderPass.ALL)"));
	}
}
