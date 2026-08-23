package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class WaypointLineWidthContractTest {
	private static final Path BOX_DRAWING =
		Path.of("src/client/java/com/wwaypoints/client/WaypointBoxDrawing.java");

	@Test
	void writesRequiredLineWidthBeforeStartingTheNextVertex() throws IOException {
		String source = Files.readString(BOX_DRAWING);
		int firstVertex = source.indexOf("VertexConsumer first = CompatVertex.lineVertex(");
		int firstWidth = source.indexOf("first.setLineWidth(lineWidth);", firstVertex);
		int secondVertex = source.indexOf("VertexConsumer second = CompatVertex.lineVertex(", firstVertex);
		int secondWidth = source.indexOf("second.setLineWidth(lineWidth);", secondVertex);
		int methodEnd = source.indexOf("\n\t}\n", secondWidth);

		assertTrue(firstVertex >= 0);
		assertTrue(firstWidth > firstVertex && firstWidth < secondVertex,
			"the first vertex must receive LineWidth before the next vertex finalizes it");
		assertTrue(secondWidth > secondVertex && secondWidth < methodEnd,
			"the second vertex must receive LineWidth before the line method returns");
	}
}
