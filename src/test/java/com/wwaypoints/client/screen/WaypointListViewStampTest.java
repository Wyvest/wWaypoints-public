package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.wwaypoints.client.Waypoint;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointListViewStampTest {
	@Test
	void unchangedListKeepsItsStamp() {
		List<ListEntry> entries = List.of(entry("a"), entry("b"));
		assertEquals(WaypointListViewStamp.entries(entries), WaypointListViewStamp.entries(new ArrayList<>(entries)));
	}

	@Test
	void rebuiltListChangesTheStampEvenWithTheSameWaypoints() {
		Waypoint a = waypoint("a");
		List<ListEntry> before = List.of(new ListEntry(a, null, null, 0, false, false));
		List<ListEntry> rebuilt = List.of(new ListEntry(a, null, null, 0, false, false));
		assertNotEquals(WaypointListViewStamp.entries(before), WaypointListViewStamp.entries(rebuilt));
	}

	@Test
	void hoverDistanceChangeChangesTheStamp() {
		long entries = WaypointListViewStamp.entries(List.of(entry("a")));
		assertEquals(WaypointListViewStamp.of(entries, "[27m]", null), WaypointListViewStamp.of(entries, "[27m]", null));
		assertNotEquals(WaypointListViewStamp.of(entries, "[27m]", null), WaypointListViewStamp.of(entries, "[28m]", null));
	}

	@Test
	void markerChangeChangesTheStampWithoutARebuild() {
		List<ListEntry> entries = List.of(entry("folder"), entry("point"));
		long editor = WaypointListViewStamp.markers(entries, entry -> entry.waypoint.getId().equals("folder") ? "EDITOR" : null);
		long viewer = WaypointListViewStamp.markers(entries, entry -> entry.waypoint.getId().equals("folder") ? "VIEWER" : null);
		long editorAgain = WaypointListViewStamp.markers(entries, entry -> entry.waypoint.getId().equals("folder") ? "EDITOR" : null);
		assertNotEquals(editor, viewer);
		assertEquals(editor, editorAgain);
	}

	private static ListEntry entry(String id) {
		return new ListEntry(waypoint(id), null, null, 0, false, false);
	}

	private static Waypoint waypoint(String id) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
