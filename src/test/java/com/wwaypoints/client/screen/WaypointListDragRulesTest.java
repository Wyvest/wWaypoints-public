package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WaypointListDragRulesTest {
	@Test
	void rejectsReadOnlyFolderHeadersAndNestedTargets() {
		ListEntry folder = folderHeader(waypoint("shared", Waypoint.Type.FOLDER));
		ListEntry member = new ListEntry(waypoint("member", Waypoint.Type.NORMAL), null, "shared", 1, false, false);
		ListEntry nested = new ListEntry(waypoint("nested", Waypoint.Type.GROUP), null, null, 2, true, false);
		for (ListEntry target : List.of(folder, member, nested)) {
			assertEquals(WaypointListDragRules.READ_ONLY_FOLDER_MESSAGE,
				WaypointListDragRules.sharedFolderPermissionReason(target, false, "shared", "nested"::equals));
		}
		ResolvedDropTarget rejected = new ResolvedDropTarget(DropMode.INVALID, new DropTarget(folder, false), 0,
			folder, WaypointListDragRules.READ_ONLY_FOLDER_MESSAGE, false);
		org.junit.jupiter.api.Assertions.assertTrue(WaypointListDropFeedbackModel.renderState(rejected, true, false, true).blockInvalid());
	}

	@Test
	void preservesWritableTargetsAndRootFolderReordering() {
		ListEntry folder = folderHeader(waypoint("shared", Waypoint.Type.FOLDER));
		assertNull(WaypointListDragRules.sharedFolderPermissionReason(folder, false, null, id -> true));
		assertNull(WaypointListDragRules.sharedFolderPermissionReason(folder, true, "shared", id -> true));
		assertNull(WaypointListDragRules.sharedFolderPermissionReason(entry(waypoint("local", Waypoint.Type.NORMAL)), false, "shared", id -> false));
	}
	private static final Predicate<String> DEATHS_FOLDER = "deaths"::equals;
	private static final Predicate<String> HOPLITE_FOLDER = "hoplite"::equals;
	private static final Predicate<Waypoint> ALLOWED_HOPLITE_MEMBER = waypoint -> waypoint != null
		&& (waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint());

	@Test
	void rejectsNonHopliteWaypointIntoHopliteFolder() {
		Waypoint normal = waypoint("normal", Waypoint.Type.NORMAL, 12, 64, 34);
		Waypoint folder = waypoint("hoplite", Waypoint.Type.FOLDER);

		assertEquals(
			"Hoplite folder only holds Hoplite waypoints.",
			invalidDropReason(entry(normal), folderHeader(folder))
		);
	}

	@Test
	void allowsHopliteWaypointIntoHopliteFolder() {
		Waypoint hoplite = waypoint("supply", Waypoint.Type.NORMAL);
		hoplite.setAutoSupplyDrop(true);
		Waypoint folder = waypoint("hoplite", Waypoint.Type.FOLDER);

		assertNull(invalidDropReason(entry(hoplite), folderHeader(folder)));
	}

	@Test
	void allowsNormalOriginWaypointIntoHopliteFolder() {
		Waypoint origin = waypoint("origin", Waypoint.Type.NORMAL, 0, -64, 0);
		Waypoint folder = waypoint("hoplite", Waypoint.Type.FOLDER);

		assertNull(invalidDropReason(entry(origin), folderHeader(folder)));
	}

	@Test
	void rejectsHopliteWaypointIntoRegularFolder() {
		Waypoint hoplite = waypoint("supply", Waypoint.Type.NORMAL);
		hoplite.setAutoSupplyDrop(true);
		Waypoint folder = waypoint("regular", Waypoint.Type.FOLDER);

		assertEquals(
			"Hoplite waypoints stay in the Hoplite folder.",
			invalidDropReason(entry(hoplite), folderHeader(folder))
		);
	}

	@Test
	void allowsNormalWaypointIntoRegularFolder() {
		Waypoint normal = waypoint("normal", Waypoint.Type.NORMAL);
		Waypoint folder = waypoint("regular", Waypoint.Type.FOLDER);

		assertNull(invalidDropReason(entry(normal), folderHeader(folder)));
	}

	private static String invalidDropReason(ListEntry draggingEntry, ListEntry dropTargetEntry) {
		return WaypointListDragRules.invalidDropReason(
			false,
			false,
			dropTargetEntry,
			draggingEntry,
			false,
			List.of(),
			DEATHS_FOLDER,
			HOPLITE_FOLDER,
			waypoint -> ALLOWED_HOPLITE_MEMBER.test(waypoint) || com.wwaypoints.client.SystemFolderService.isManualHopliteOriginWaypoint(waypoint),
			ALLOWED_HOPLITE_MEMBER
		);
	}

	private static ListEntry entry(Waypoint waypoint) {
		return new ListEntry(waypoint, null, null, 0, false, false);
	}

	private static ListEntry folderHeader(Waypoint waypoint) {
		return new ListEntry(waypoint, null, null, 0, false, true);
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return waypoint(id, type, 0, 64, 0);
	}

	private static Waypoint waypoint(String id, Waypoint.Type type, int x, int y, int z) {
		return new Waypoint(id, new net.minecraft.core.BlockPos(x, y, z), id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
