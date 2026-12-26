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
	void readsAHeightThatFollowsThePlayerAsCopyCoordsWritesIt() {
		Waypoint waypoint = new Waypoint("id", new BlockPos(120, 70, -45), "", 0xFFFFFF, "", false, Waypoint.Type.NORMAL);
		waypoint.setDynamicY(true);
		for (double offset : new double[] {0.0, 2.0, -3.0, -1.5, 2.5E-4, -2.5E-4, 1.0E10}) {
			waypoint.setDynamicYOffset(offset);

			WaypointCoordinateClipboardParser.Parsed parsed =
				WaypointCoordinateClipboardParser.parse("120 " + waypoint.getDynamicYLabel() + " -45");

			assertEquals(offset, parsed.dynamicYOffset());
			assertEquals(new BlockPos(120, 70, -45), parsed.positionAt(70));
		}
	}

	@Test
	void fixedCoordinatesStillWinOverAnEarlierDynamicHeight() {
		WaypointCoordinateClipboardParser.Parsed parsed =
			WaypointCoordinateClipboardParser.parse("Tunnel (120 ~ -45), Base (12 64 20)");

		assertNull(parsed.dynamicYOffset());
		assertEquals(new BlockPos(12, 64, 20), parsed.position());
		assertEquals("Tunnel (120 ~ -45), Base", parsed.namePrefix());
	}

	@Test
	void dynamicHeightNeedsWholeNumbersAroundIt() {
		assertNull(WaypointCoordinateClipboardParser.parse("120 ~ 14.5"));
		assertNull(WaypointCoordinateClipboardParser.parse("1.5 ~ 14"));
		assertNull(WaypointCoordinateClipboardParser.parse("120 ~2x 14"));
		assertEquals("Tunnel", WaypointCoordinateClipboardParser.parse("Tunnel (120 ~2 -45)").namePrefix());
	}

	@Test
	void fixedHeightHasNoDynamicOffset() {
		WaypointCoordinateClipboardParser.Parsed parsed = WaypointCoordinateClipboardParser.parse("120 64 -45");

		assertNull(parsed.dynamicYOffset());
		assertEquals(new BlockPos(120, 64, -45), parsed.positionAt(70));
	}

	@Test
	void parsesSignedCommaSeparatedCoordinates() {
		WaypointCoordinateClipboardParser.Parsed parsed =
			WaypointCoordinateClipboardParser.parse("+8, 70, -12");

		assertEquals(new BlockPos(8, 70, -12), parsed.position());
		assertEquals("", parsed.namePrefix());
	}
}
