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

	@Test
	void sendUsesSelectAllWithoutRequiringAPrimaryWaypoint() {
		Waypoint first = waypoint("first", 0, 0, 0);
		Waypoint second = waypoint("second", 1, 0, 0);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(first, second), Map.of(), Map.of(), Map.of());
		assertEquals(List.of(second, first), WaypointMultiActionService.sharingSelection(null,
			new HashSet<>(List.of("first", "second")), manager, List.of(entry(second), entry(first))));
	}

	@Test
	void sendUsesActualSelectedIdsInsteadOfAnUnrelatedPrimaryWaypoint() {
		Waypoint first = waypoint("first", 0, 0, 0);
		Waypoint second = waypoint("second", 1, 0, 0);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(first, second), Map.of(), Map.of(), Map.of());
		assertEquals(List.of(second), WaypointMultiActionService.sharingSelection(first,
			new HashSet<>(List.of("second")), manager, List.of()));
		assertTrue(WaypointMultiActionService.sharingSelection(first,
			new HashSet<>(List.of("removed")), manager, List.of()).isEmpty());
	}

	@Test
	void ordinarySingleSelectionAndNoSelectionRetainTheirSendBehavior() {
		Waypoint first = waypoint("first", 0, 0, 0);
		WaypointManager manager = new WaypointManager();
		assertEquals(List.of(first), WaypointMultiActionService.sharingSelection(first, java.util.Set.of(), manager, List.of()));
		assertTrue(WaypointMultiActionService.sharingSelection(null, java.util.Set.of(), manager, List.of()).isEmpty());
	}

	private static ListEntry entry(Waypoint waypoint) {
		return new ListEntry(waypoint, null, null, 0, false, false);
	}

	private static Waypoint waypoint(String id, int x, int y, int z) {
		return new Waypoint(id, new BlockPos(x, y, z), id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
