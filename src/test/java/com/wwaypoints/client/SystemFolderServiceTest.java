package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

	@Test
	void anOrdinaryFolderNamedHopliteIsLeftAlone() {
		WaypointManager manager = new WaypointManager();
		Waypoint own = manager.createEmptyFolder("Hoplite", 0x123456);
		own.setIconId("minecraft:stone");
		Waypoint home = manager.createWaypoint(new BlockPos(5, 64, 5), "Home", 0, "", false, Waypoint.Type.NORMAL);
		assertTrue(manager.addMemberToFolder(own, home));

		assertFalse(SystemFolderService.isHopliteFolder(own));
		assertFalse(SystemFolderService.syncHopliteFolder(manager, true, Waypoint::isAutoSupplyDrop));

		Waypoint drop = manager.createWaypoint(new BlockPos(90, 64, 5), "Drop", 0, "", false, Waypoint.Type.NORMAL);
		drop.setAutoSupplyDrop(true);
		assertTrue(SystemFolderService.syncHopliteFolder(manager, true, Waypoint::isAutoSupplyDrop));
		Waypoint automatic = manager.getById(manager.getFolderIdForWaypoint(drop.getId()));
		assertNotSame(own, automatic);
		assertTrue(SystemFolderService.isHopliteFolder(automatic));

		// Losing the last marker removes the automatic folder only.
		manager.removeWaypoint(drop);
		assertTrue(SystemFolderService.syncHopliteFolder(manager, true, Waypoint::isAutoSupplyDrop));
		assertNull(manager.getById(automatic.getId()));
		assertSame(own, manager.getById(own.getId()));
		assertEquals(own.getId(), manager.getFolderIdForWaypoint(home.getId()));
		assertEquals("minecraft:stone", own.getIconId());
		assertEquals(0x123456, own.getColor());
	}
}
