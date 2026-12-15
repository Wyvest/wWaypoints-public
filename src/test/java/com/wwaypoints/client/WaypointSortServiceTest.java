package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSortServiceTest {
	@Test
	void naturalOrderingHandlesNumbersAndLeadingZeroes() {
		assertBefore("Waypoint 2", "Waypoint 10");
		assertBefore("Waypoint 2", "Waypoint 02");
		assertBefore("alpha", "Beta");
	}

	@Test
	void savedProximityOrderUsesAllMembersAndBreaksClumpDistanceTiesById() {
		Waypoint group = entry("group", 90, Waypoint.Type.GROUP);
		Waypoint hidden = entry("hidden", 2, Waypoint.Type.NORMAL);
		hidden.setHidden(true);
		Waypoint other = entry("other", 4, Waypoint.Type.NORMAL);
		Waypoint clump = entry("clump", 90, Waypoint.Type.CLUMP);
		GroupData members = new GroupData("group");
		members.addMember("hidden");
		ClumpData blocks = new ClumpData("clump");
		blocks.putMember(new ClumpData.Member(new BlockPos(3, 0, 0), "", 0, null));
		blocks.putMember(new ClumpData.Member(new BlockPos(5, 0, 0), "", 0, null));
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(other, clump, group, hidden), Map.of("clump", blocks), Map.of("group", members));

		WaypointSortService.sortAll(manager, ModConfig.WaypointMenuSortOrder.PROXIMITY, BlockPos.ZERO);
		assertEquals(List.of(group, clump, other, hidden), manager.getWaypoints());
		hidden.setPosition(new BlockPos(8, 0, 0));
		WaypointSortService.sortAll(manager, ModConfig.WaypointMenuSortOrder.PROXIMITY, BlockPos.ZERO);
		assertEquals(List.of(clump, other, group, hidden), manager.getWaypoints());
	}

	private static Waypoint entry(String id, int x, Waypoint.Type type) {
		return new Waypoint(id, new BlockPos(x, 0, 0), id, 0xFFFFFF, "minecraft:stone", false, type);
	}

	private static void assertBefore(String left, String right) {
		assertTrue(
			WaypointSortService.compareNatural(left, right) < 0,
			() -> left + " should sort before " + right
		);
	}
}
