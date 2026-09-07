package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wwaypoints.client.Waypoint;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointDragSelectionModelTest {
	@Test
	void rootAndGroupedEntriesAreMixedRegardlessOfVisibleOrder() {
		ListEntry root = entry("root", null, null, 0);
		ListEntry grouped = entry("grouped", "group", null, 1);

		assertMixedInVisibleOrder(List.of(root, grouped), root, List.of("root", "grouped"));
		assertMixedInVisibleOrder(List.of(grouped, root), grouped, List.of("grouped", "root"));
	}

	@Test
	void rootAndFolderEntriesAreMixedRegardlessOfVisibleOrder() {
		ListEntry root = entry("root", null, null, 0);
		ListEntry nested = entry("nested", null, "folder", 1);

		assertMixedInVisibleOrder(List.of(root, nested), root, List.of("root", "nested"));
		assertMixedInVisibleOrder(List.of(nested, root), nested, List.of("nested", "root"));
	}

	private static void assertMixedInVisibleOrder(
		List<ListEntry> entries,
		ListEntry draggingEntry,
		List<String> expectedOrder
	) {
		WaypointDragSelectionModel.Selection selection = WaypointDragSelectionModel.capture(
			draggingEntry,
			Set.copyOf(expectedOrder),
			entries
		);

		assertEquals(expectedOrder, selection.orderedIds());
		assertTrue(selection.mixedContainers());
	}

	private static ListEntry entry(String id, String groupId, String folderId, int indent) {
		Waypoint waypoint = new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		return new ListEntry(waypoint, groupId, folderId, indent, false, false);
	}
}
