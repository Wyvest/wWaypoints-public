package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WaypointListCoordinateFieldsTest {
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
