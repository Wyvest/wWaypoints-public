package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class WaypointTypeDefaultsUtilTest {
	@Test
	void normalizeTypeFallsBackToNormal() {
		assertEquals(Waypoint.Type.NORMAL, WaypointTypeDefaultsUtil.normalizeType(null));
		assertEquals(Waypoint.Type.CLUMP, WaypointTypeDefaultsUtil.normalizeType(Waypoint.Type.CLUMP));
	}

	@Test
	void copyDefaultsReturnsIndependentDefaults() {
		ModConfig.TypeDefaults src = new ModConfig.TypeDefaults();
		src.iconId = "minecraft:stone";
		src.showDistance = true;

		ModConfig.TypeDefaults copy = WaypointTypeDefaultsUtil.copyDefaults(src);

		assertNotSame(src, copy);
		assertEquals("minecraft:stone", copy.iconId);
		assertEquals(src.showDistance, copy.showDistance);
		assertNotNull(WaypointTypeDefaultsUtil.copyDefaults(null));
	}
}
