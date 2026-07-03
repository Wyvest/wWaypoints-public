package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointManagerVisibilityTest {
	@Test
	void noRenderDisplayModeDoesNotHideWaypointRow() {
		Waypoint waypoint = waypoint("waypoint", Waypoint.Type.NORMAL);
		waypoint.setDisplayMode(Waypoint.DisplayMode.HIDDEN);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(waypoint), Map.of());

		assertFalse(manager.isHiddenIncludingGroup(waypoint));

		waypoint.setHidden(true);

		assertTrue(manager.isHiddenIncludingGroup(waypoint));
	}

	@Test
	void hiddenContainerFlagStillHidesMembers() {
		Waypoint group = waypoint("group", Waypoint.Type.GROUP);
		group.setHidden(true);
		Waypoint member = waypoint("member", Waypoint.Type.NORMAL);
		GroupData groupData = new GroupData(group.getId());
		groupData.addMember(member.getId());
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(group, member), Map.of(), Map.of(group.getId(), groupData));

		assertTrue(manager.isHiddenIncludingGroup(member));
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
