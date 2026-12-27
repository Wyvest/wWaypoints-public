package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointListUndoControllerTest {
	@Test
	void groupingRecordsTheListAsItWasAfterTheEarlierRename() {
		Waypoint first = waypoint("first", 0);
		Waypoint second = waypoint("second", 1);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(first, second), Map.of(), Map.of(), Map.of());
		Supplier<UndoState> capture = () -> WaypointUndoSnapshotService.capture(manager, null, Set.of(), 0.0, 0.0, "");
		List<UndoState> history = new ArrayList<>();
		first.setName("Renamed");

		Waypoint group = WaypointListUndoController.recordAction(
			capture, () -> manager.createGroup("", List.of(first, second)), history::add);

		assertNotNull(group);
		assertEquals(1, history.size());
		UndoState before = history.get(0);
		manager.replaceAll(before.waypoints, before.clumpsById, before.groupsById, before.foldersById);
		assertNull(manager.getById(group.getId()));
		assertEquals("Renamed", manager.getById("first").getName());
	}

	@Test
	void refusedActionAddsNoUndoStep() {
		List<UndoState> history = new ArrayList<>();
		assertNull(WaypointListUndoController.recordAction(() -> null, () -> null, history::add));
		assertTrue(history.isEmpty());
	}

	private static Waypoint waypoint(String id, int x) {
		return new Waypoint(id, new BlockPos(x, 0, 0), id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
