package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemFolderServiceTest {
	@Test
	void hopliteFolderAllowsManualNormalOriginWaypointOnlyAsSpecialCase() {
		assertTrue(SystemFolderService.isHopliteFolderMemberAllowed(normal("origin", 0, -64, 0), waypoint -> false));
		assertFalse(SystemFolderService.isHopliteFolderMemberAllowed(normal("offsetX", 1, -64, 0), waypoint -> false));
		assertFalse(SystemFolderService.isHopliteFolderMemberAllowed(normal("offsetZ", 0, 320, -1), waypoint -> false));

		Waypoint deathAtOrigin = normal("death", 0, 64, 0);
		deathAtOrigin.setDeathWaypoint(true);
		assertFalse(SystemFolderService.isHopliteFolderMemberAllowed(deathAtOrigin, waypoint -> false));
	}

	@Test
	void hopliteFolderStillAllowsAutoHopliteWaypointsAwayFromOrigin() {
		Waypoint supplyDrop = normal("supply", 120, 80, -240);
		supplyDrop.setAutoSupplyDrop(true);

		assertTrue(SystemFolderService.isHopliteFolderMemberAllowed(supplyDrop, Waypoint::isAutoSupplyDrop));
	}

	private static Waypoint normal(String id, int x, int y, int z) {
		return new Waypoint(id, new BlockPos(x, y, z), id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
