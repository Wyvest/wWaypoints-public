package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wwaypoints.client.Waypoint;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointListSelectionControllerTest {
	@Test
	void searchProtectsPrefilledCoordinatesAndStyleOnlyDraftsButAllowsAnEmptyEditor() {
		assertTrue(WaypointListCreateActions.hasDraftInput(false, "", "14", "", "19"));
		assertTrue(WaypointListCreateActions.hasDraftInput(false, "Base", "", "", ""));
		assertTrue(WaypointListCreateActions.hasDraftInput(false, "", "", "-12", ""));
		assertTrue(WaypointListCreateActions.hasDraftInput(false, "", "", "", "0"));
		assertTrue(WaypointListCreateActions.hasDraftInput(true, "", "", "", ""));
		assertFalse(WaypointListCreateActions.hasDraftInput(false, "", " ", "", ""));
	}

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
	void keyboardSearchSelectsOnlyDirectHitsInDisplayedOrder() {
		List<ListEntry> entries = List.of(
			entry(waypoint("folder", Waypoint.Type.FOLDER), true, false, 0),
			entry(waypoint("group", Waypoint.Type.GROUP), false, true, 1),
			entry(waypoint("leaf", Waypoint.Type.NORMAL), false, false, 2),
			entry(waypoint("loose", Waypoint.Type.CLUMP), false, false, 0));
		assertEquals(2, WaypointListKeyHandler.firstSearchMatch(entries, Set.of("loose", "leaf")));
		assertEquals(1, WaypointListKeyHandler.firstSearchMatch(entries, Set.of("group", "leaf")));
		assertEquals(0, WaypointListKeyHandler.firstSearchMatch(entries, Set.of("folder")));
		assertEquals(-1, WaypointListKeyHandler.firstSearchMatch(entries, Set.of("outside")));
	}

	@Test
	void editingAnActiveResultKeepsItVisibleOnlyWhileSelectedAndDoesNotAddSearchHits() {
		Set<String> hits = Set.of("match");
		Set<String> edits = new HashSet<>(List.of("renamed", "moved", "deselected"));
		Set<String> displayed = WaypointListSearchListModel.displayedIds(hits, edits, "renamed", Set.of("moved"));
		assertEquals(Set.of("renamed", "match", "moved"), displayed);
		assertEquals(Set.of("match"), hits);
		List<ListEntry> entries = List.of(
			entry(waypoint("renamed", Waypoint.Type.NORMAL), false, false, 0),
			entry(waypoint("match", Waypoint.Type.NORMAL), false, false, 0),
			entry(waypoint("moved", Waypoint.Type.NORMAL), false, false, 0));
		assertEquals(List.of("match"), WaypointListSelectionController.selectAllIds(entries, true, hits));
		assertEquals(hits, WaypointListSearchListModel.displayedIds(hits, edits, "match", Set.of()));
		assertEquals(hits, WaypointListSearchListModel.displayedIds(hits, edits, "renamed", Set.of()));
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

	@Test
	void foldingAFolderLeavesOutItsChildrenEvenWhileTheyAreStillClosing() {
		ListEntry folder = entry(waypoint("folder", Waypoint.Type.FOLDER), true, false, 0);
		ListEntry group = entry(waypoint("group", Waypoint.Type.GROUP), false, true, 1);
		ListEntry member = entry(waypoint("member", Waypoint.Type.NORMAL), false, false, 2);
		ListEntry child = entry(waypoint("child", Waypoint.Type.NORMAL), false, false, 1);
		ListEntry root = entry(waypoint("root", Waypoint.Type.NORMAL), false, false, 0);
		List<ListEntry> entries = List.of(folder, group, member, child, root);

		assertEquals(List.of(folder, root), WaypointListSelectionController.rowsOutsideClosed(entries, Set.of("folder")));
		assertEquals(List.of(folder, group, child, root), WaypointListSelectionController.rowsOutsideClosed(entries, Set.of("group")));
		assertEquals(entries, WaypointListSelectionController.rowsOutsideClosed(entries, Set.of()));
	}

	@Test
	void shiftBoxStartsFromTheRowTheFirstBoxSelected() {
		Waypoint first = waypoint("first", Waypoint.Type.NORMAL);

		assertEquals(Set.of("first"), WaypointListMarqueeController.additiveBase(Set.of(), first));
		assertEquals(Set.of("second", "third"), WaypointListMarqueeController.additiveBase(Set.of("second", "third"), first));
		assertEquals(Set.of(), WaypointListMarqueeController.additiveBase(Set.of(), null));
	}

	private static ListEntry entry(Waypoint waypoint, boolean folderHeader, boolean groupHeader, int indent) {
		return new ListEntry(waypoint, null, folderHeader ? waypoint.getId() : null, indent, groupHeader, folderHeader);
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
