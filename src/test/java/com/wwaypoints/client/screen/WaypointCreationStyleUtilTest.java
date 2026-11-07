package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointCreationStyle;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class WaypointCreationStyleUtilTest {
	@Test
	void normalizeTypeFallsBackToNormal() {
		assertEquals(Waypoint.Type.NORMAL, WaypointCreationStyleUtil.normalizeType(null));
		assertEquals(Waypoint.Type.CLUMP, WaypointCreationStyleUtil.normalizeType(Waypoint.Type.CLUMP));
	}

	@Test
	void copyStyleReturnsIndependentDefaults() {
		WaypointCreationStyle src = new WaypointCreationStyle();
		src.iconId = "minecraft:stone";
		src.showDistance = true;

		WaypointCreationStyle copy = WaypointCreationStyleUtil.copyStyle(src);

		assertNotSame(src, copy);
		assertEquals("minecraft:stone", copy.iconId);
		assertEquals(src.showDistance, copy.showDistance);
		assertNotNull(WaypointCreationStyleUtil.copyStyle(null));
	}
}
