package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WaypointCoordinateClipboardParserTest {
	@Test
	void parsesNamedCoordinatesAndRemovesTrailingDelimiter() {
		WaypointCoordinateClipboardParser.Parsed parsed =
			WaypointCoordinateClipboardParser.parse("Village — (120 64 -45)");

		assertEquals(new BlockPos(120, 64, -45), parsed.position());
		assertEquals("Village", parsed.namePrefix());
	}

	@Test
	void rejectsJsonClipboardPayloads() {
		assertNull(WaypointCoordinateClipboardParser.parse("{\"waypoints\":[]}"));
		assertNull(WaypointCoordinateClipboardParser.parse("[1, 2, 3]"));
	}

	@Test
	void parsesSignedCommaSeparatedCoordinates() {
		WaypointCoordinateClipboardParser.Parsed parsed =
			WaypointCoordinateClipboardParser.parse("+8, 70, -12");

		assertEquals(new BlockPos(8, 70, -12), parsed.position());
		assertEquals("", parsed.namePrefix());
	}
}
