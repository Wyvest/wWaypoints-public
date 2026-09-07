package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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

	@Test
	void selectedWaypointsFollowVisibleListOrderInsteadOfSetIterationOrder() {
		Waypoint first = waypoint("first", 0, 0, 0);
		Waypoint second = waypoint("second", 1, 0, 0);
		Waypoint third = waypoint("third", 2, 0, 0);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(third, second, first), Map.of(), Map.of(), Map.of());

		List<Waypoint> selected = WaypointMultiActionService.selectedWaypoints(
			new HashSet<>(List.of("third", "first")),
			manager,
			List.of(entry(second), entry(first), entry(third))
		);

		assertEquals(List.of(first, third), selected);
	}

	private static ListEntry entry(Waypoint waypoint) {
		return new ListEntry(waypoint, null, null, 0, false, false);
	}

	private static Waypoint waypoint(String id, int x, int y, int z) {
		return new Waypoint(id, new BlockPos(x, y, z), id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
