package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointManagerEmptyGroupTest {
	@Test
	void emptyGroupIsRetainedAsARealContainer() {
		WaypointManager manager = new WaypointManager();

		Waypoint group = manager.createEmptyGroup("New Group", new BlockPos(12, 64, -8), 0xAABBCC);

		assertNotNull(group);
		assertEquals(Waypoint.Type.GROUP, group.getType());
		assertSame(group, manager.getById(group.getId()));
		assertTrue(manager.getWaypoints().contains(group));
		assertNotNull(manager.getGroupData(group.getId()));
		assertTrue(manager.getGroupData(group.getId()).getMemberIds().isEmpty());
	}
}
