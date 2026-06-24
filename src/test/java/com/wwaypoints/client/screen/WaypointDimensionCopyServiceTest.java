package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointDimensionCopyServiceTest {
	@Test
	void copiedWaypointPreservesUserVisibleAndBehavioralFields() {
		Waypoint source = waypoint("old", 8, 70, 16);
		source.setHidden(true);
		source.setAutoPickWaypoint(true);
		source.setDeleteOnArrivalOverride(false);
		source.setRenderThroughWallsOverride(true);
		source.setLabelFadeRangeOverride(10.0f, 40.0f);

		Waypoint copy = WaypointDimensionCopyService.copyWaypointWithNewId(source, "new");

		assertEquals("new", copy.getId());
		assertEquals(source.getName(), copy.getName());
		assertEquals(source.getX(), copy.getX());
		assertEquals(source.getY(), copy.getY());
		assertEquals(source.getZ(), copy.getZ());
		assertTrue(copy.isHidden());
		assertTrue(copy.isAutoPickWaypoint());
		assertFalse(copy.hasDeleteOnArrivalOverride());
		assertTrue(copy.hasRenderThroughWallsOverride());
		assertTrue(copy.getRenderThroughWallsOverride());
		assertTrue(copy.hasLabelFadeRangeOverride());
		assertEquals(10.0f, copy.getLabelFadeStartBlocksOverride());
		assertEquals(40.0f, copy.getLabelFadeEndBlocksOverride());
	}

	private static Waypoint waypoint(String id, int x, int y, int z) {
		return new Waypoint(id, new BlockPos(x, y, z), "Name", 0x336699, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
