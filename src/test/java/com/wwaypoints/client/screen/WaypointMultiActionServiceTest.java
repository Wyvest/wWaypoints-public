package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wwaypoints.client.Waypoint;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointMultiActionServiceTest {
	@Test
	void connectActionUsesAreaLimit() {
		assertTrue(WaypointMultiActionService.availableActions(List.of(
			waypoint("first", 0, 0, 0),
			waypoint("second", 0, 0, 33)
		)).contains(MultiAction.CONNECT));

		assertFalse(WaypointMultiActionService.availableActions(List.of(
			waypoint("first", 0, 0, 0),
			waypoint("second", 31, 31, 31)
		)).contains(MultiAction.CONNECT));
	}

	private static Waypoint waypoint(String id, int x, int y, int z) {
		return new Waypoint(id, new BlockPos(x, y, z), id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
