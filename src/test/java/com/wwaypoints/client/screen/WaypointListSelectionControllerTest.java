package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.wwaypoints.client.Waypoint;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointListSelectionControllerTest {
	@Test
	void searchSelectAllExcludesContextOnlyAncestors() {
		ListEntry ancestor = entry(waypoint("ancestor", Waypoint.Type.FOLDER), true, false, 0);
		ListEntry match = entry(waypoint("match", Waypoint.Type.NORMAL), false, false, 1);
		List<ListEntry> entries = List.of(ancestor, match);

		assertEquals(
			List.of("match"),
			WaypointListSelectionController.selectAllIds(entries, true, Set.of("match"))
		);
		assertEquals(
			List.of("ancestor", "match"),
			WaypointListSelectionController.selectAllIds(entries, false, Set.of())
		);
	}

	@Test
	void reconciliationDropsFilteredAndOutOfScopeSelectionsInVisibleOrder() {
		ListEntry ancestor = entry(waypoint("ancestor", Waypoint.Type.FOLDER), true, false, 0);
		ListEntry second = entry(waypoint("second", Waypoint.Type.NORMAL), false, false, 1);
		ListEntry first = entry(waypoint("first", Waypoint.Type.NORMAL), false, false, 1);

		assertEquals(
			List.of("second", "first"),
			WaypointListSelectionController.visibleSelectedIdsInListOrder(
				Set.of("hidden", "ancestor", "first", "second"),
				List.of(ancestor, second, first),
				true,
				Set.of("first", "second")
			)
		);
	}

	private static ListEntry entry(Waypoint waypoint, boolean folderHeader, boolean groupHeader, int indent) {
		return new ListEntry(waypoint, null, folderHeader ? waypoint.getId() : null, indent, groupHeader, folderHeader);
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
