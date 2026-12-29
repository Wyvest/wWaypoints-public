package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListHitGeometryTest {
	@Test
	void animatedRowsUseTheirRenderedOffsetAndTopmostZOrder() {
		ListEntry first = entry("first", 0);
		ListEntry revealing = entry("revealing", 0);
		List<ListEntry> entries = List.of(first, revealing);
		double[] tops = {10.0, 30.0};
		double[] clipTops = {0.0, 28.0};
		double[] clipBottoms = {100.0, 100.0};
		float[] reveals = {1.0f, 0.5f};

		assertSame(revealing, WaypointListHitGeometry.entryAt(
			28.0, entries, tops, clipTops, clipBottoms, reveals, 0, 100, 20));
		assertSame(first, WaypointListHitGeometry.entryAt(
			27.0, entries, tops, clipTops, clipBottoms, reveals, 0, 100, 20));
	}

	@Test
	void clippedRowCannotBeHitOutsideItsVisiblePixels() {
		ListEntry row = entry("row", 0);
		List<ListEntry> entries = List.of(row);

		assertNull(WaypointListHitGeometry.entryAt(
			9.0, entries, new double[]{0.0}, new double[]{10.0}, new double[]{15.0},
			new float[]{1.0f}, 0, 100, 20));
		assertSame(row, WaypointListHitGeometry.entryAt(
			12.0, entries, new double[]{0.0}, new double[]{10.0}, new double[]{15.0},
			new float[]{1.0f}, 0, 100, 20));
		assertNull(WaypointListHitGeometry.entryAt(
			16.0, entries, new double[]{0.0}, new double[]{10.0}, new double[]{15.0},
			new float[]{1.0f}, 0, 100, 20));
		DropTarget target = WaypointListHitGeometry.visibleRowDropTarget(
			12.0, entries, new double[]{0.0}, new double[]{10.0}, new double[]{15.0},
			new float[]{1.0f}, 0, 100, 20);
		assertSame(row, target.entry);
		assertFalse(target.dropAfter);
		assertNull(WaypointListHitGeometry.visibleRowDropTarget(
			16.0, entries, new double[]{0.0}, new double[]{10.0}, new double[]{15.0},
			new float[]{1.0f}, 0, 100, 20));
	}

	@Test
	void containerDropMidpointUsesOnlyVisibleBlockGeometry() {
		ListEntry folder = folder("folder", 0);
		ListEntry child = entry("child", 1);
		List<ListEntry> entries = List.of(folder, child);
		double[] tops = {0.0, 20.0};
		double[] clipTops = {10.0, 10.0};
		double[] clipBottoms = {100.0, 40.0};
		float[] reveals = {1.0f, 1.0f};

		DropTarget before = WaypointListHitGeometry.containerBlockDropTarget(
			folder, 22.0, entries, tops, clipTops, clipBottoms, reveals, 0, 100, 20);
		DropTarget after = WaypointListHitGeometry.containerBlockDropTarget(
			folder, 30.0, entries, tops, clipTops, clipBottoms, reveals, 0, 100, 20);

		assertFalse(before.dropAfter);
		assertTrue(after.dropAfter);
	}

	@Test
	void folderIsOnlyHoveredWhileThePointerIsInsideTheList() {
		ListEntry folder = folder("folder", 0);
		List<ListEntry> entries = List.of(folder);
		double[] tops = {10.0};
		float[] reveals = {1.0f};

		assertSame(folder, WaypointListHitGeometry.hoveredContainerEntry(
			150.0, 15.0, entries, tops, null, null, reveals, 100, 0, 200, 100, 20));
		assertNull(WaypointListHitGeometry.hoveredContainerEntry(
			301.0, 15.0, entries, tops, null, null, reveals, 100, 0, 200, 100, 20));
		assertNull(WaypointListHitGeometry.hoveredContainerEntry(
			99.0, 15.0, entries, tops, null, null, reveals, 100, 0, 200, 100, 20));
	}

	@Test
	void releaseBesideOrAboveTheListIsRefusedEvenWhenALastRootRowCouldTakeIt() {
		List<ListEntry> entries = List.of(folder("folder", 0), entry("child", 1), entry("last", 0));
		assertSame(entries.get(2), WaypointListHitGeometry.emptySpaceDropTarget(entries, java.util.Set.of("child")).entry);

		// List: x 100 to 300, y 0 to 100.
		assertFalse(accepts(400.0, 50.0, true), "details pane");
		assertFalse(accepts(400.0, 150.0, true), "below the details pane");
		assertFalse(accepts(90.0, 150.0, true), "below and left of the list");
		assertFalse(accepts(90.0, -20.0, true), "above and left of the list");
		assertFalse(accepts(90.0, 50.0, false), "a root row pulled left");
		assertTrue(accepts(90.0, 50.0, true), "a child pulled left out of its folder");
		assertTrue(accepts(200.0, 90.0, false), "blank list space");
	}

	@Test
	void releaseStraightBelowTheListGoesLast() {
		assertTrue(accepts(200.0, 150.0, false), "a root row");
		assertTrue(accepts(200.0, 150.0, true), "a row from a folder");
		assertTrue(accepts(100.0, 101.0, false), "left edge");
		assertTrue(accepts(300.0, 101.0, false), "right edge");
		assertFalse(WaypointListDropController.isBelowList(200.0, 100.0, 100, 0, 200, 100), "the last pixel is still the list");
		assertFalse(WaypointListDropController.isBelowList(200.0, -1.0, 100, 0, 200, 100), "above the list");
	}

	private static boolean accepts(double x, double y, boolean inFolder) {
		return WaypointListDropController.isBelowList(x, y, 100, 0, 200, 100) || WaypointListDropController.acceptsUntargetedDrop(
			WaypointListHitGeometry.listContains(x, y, 100, 0, 200, 100),
			WaypointListRules.isDragOutOfContainer(x, 100, 6, 1, inFolder), x, y, 100, 0, 100);
	}

	@Test
	void fixedDeathsFolderIsExcludedFromFolderReorderAnchors() {
		ListEntry ordinary = folder("ordinary", 0);
		ListEntry deaths = folder("deaths", 0);
		ListEntry child = entry("child", 1);

		List<ListEntry> entries = List.of(ordinary, deaths, child);
		List<Integer> anchors = WaypointListHitGeometry.folderIndices(
			entries,
			entry -> WaypointListDragRules.isFixedDeathsFolder(entry, "deaths"::equals)
		);

		assertEquals(List.of(0), anchors);
		DropTarget target = WaypointListHitGeometry.folderReorderTarget(
			35.0, anchors, entries, index -> index * 20, 18);
		assertSame(ordinary, target.entry);
		assertTrue(target.dropAfter);
	}

	private static ListEntry entry(String id, int indent) {
		return new ListEntry(waypoint(id, Waypoint.Type.NORMAL), null, null, indent, false, false);
	}

	private static ListEntry folder(String id, int indent) {
		return new ListEntry(waypoint(id, Waypoint.Type.FOLDER), null, id, indent, false, true);
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
