package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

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

	@Test
	void everyBlockOfAClumpInTheDestinationIsOccupied() {
		BlockPos anchor = new BlockPos(1, 64, 1);
		BlockPos second = new BlockPos(2, 64, 1);
		Waypoint clump = new Waypoint("clump", anchor, "Clump", 0x336699, "minecraft:stone", false, Waypoint.Type.CLUMP);
		ClumpData data = new ClumpData("clump");
		data.putMember(new ClumpData.Member(anchor, "", 0x336699, "minecraft:stone"));
		data.putMember(new ClumpData.Member(second, "", 0x336699, "minecraft:stone"));

		assertTrue(WaypointDimensionCopyService.hasWaypointAtPosition(List.of(clump), Map.of("clump", data), anchor));
		assertTrue(WaypointDimensionCopyService.hasWaypointAtPosition(List.of(clump), Map.of("clump", data), second));
		assertFalse(WaypointDimensionCopyService.hasWaypointAtPosition(List.of(clump), Map.of("clump", data), second.above()));
	}

	private static Waypoint waypoint(String id, int x, int y, int z) {
		return new Waypoint(id, new BlockPos(x, y, z), "Name", 0x336699, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
