package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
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

	@Test
	void draggingASelectedFolderByItsSelectedChildMovesTheFolder() {
		ListEntry folder = entry("folder", null, "folder", 0, true);
		ListEntry child = entry("child", null, "folder", 1);
		ListEntry other = entry("other", null, null, 0);
		List<ListEntry> entries = List.of(folder, child, other);

		assertSame(folder, source(child, Set.of("folder", "child"), entries));
		assertSame(child, source(child, Set.of(), entries));
		assertSame(other, source(other, Set.of("child", "other"), entries));
	}

	private static ListEntry source(ListEntry dragging, Set<String> selected, List<ListEntry> entries) {
		return WaypointDragSelectionModel.effectiveSource(
			dragging, WaypointDragSelectionModel.capture(dragging, selected, entries), entries);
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
		return entry(id, groupId, folderId, indent, false);
	}

	private static ListEntry entry(String id, String groupId, String folderId, int indent, boolean folderHeader) {
		Waypoint waypoint = new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		return new ListEntry(waypoint, groupId, folderId, indent, false, folderHeader);
	}
}
