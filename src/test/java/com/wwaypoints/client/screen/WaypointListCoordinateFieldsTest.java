package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListCoordinateFieldsTest {
	@Test
	void focusedPasteAcceptsTheExponentCopyCoordsWrites() {
		assertTrue(WaypointListCoordinateFields.isCoordinatePasteText("120 ~2.5E-4 -45"));
		assertTrue(WaypointListCoordinateFields.isYCoordinateFieldValue("~2.5E-4"));
		assertFalse(WaypointListCoordinateFields.isCoordinatePasteText("Base 120 64 -45"));
	}

	@Test
	void threePastedCoordinatesAreRecognisedWhateverTheyReplace() {
		for (String text : new String[]{"1 2 30", "123456 64 -200", " -1  ~2.5  3 ", "1 ~ 3"}) {
			assertTrue(WaypointListCoordinateFields.isCoordinateTriple(text), text);
		}
	}

	@Test
	void typingOrPastingOneNumberIsNotATriple() {
		for (String text : new String[]{null, "", "-", "~", "123456", "-45", "~2.5", "12 ", "1 2", "1 2 3 4", "1 - 3", "~ 2 3", "Base 1 2 3"}) {
			assertFalse(WaypointListCoordinateFields.isCoordinateTriple(text), text);
		}
	}

	@Test
	void dynamicHeightAlwaysHasAStoredHeight() {
		Waypoint selected = new Waypoint("id", new BlockPos(1, 70, 1), "", 0xFFFFFF, "", false, Waypoint.Type.NORMAL);
		BlockPos standing = new BlockPos(5, 90, 5);

		assertEquals(70, WaypointListCoordinateFields.dynamicYFallback(selected, false, standing));
		assertEquals(90, WaypointListCoordinateFields.dynamicYFallback(null, false, standing));
		assertNull(WaypointListCoordinateFields.dynamicYFallback(null, true, standing), "the draft's own hint is used");
		assertNull(WaypointListCoordinateFields.dynamicYFallback(null, false, null));
	}
}
