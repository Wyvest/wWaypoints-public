package com.wwaypoints.client.sharing;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyNewWaypointPlacementTest {
	@Test
	void placesOrdinaryWaypointsAndClumpsInEditablePartyFolder() {
		WaypointManager manager = new WaypointManager();
		Waypoint folder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint waypoint = waypoint(manager, Waypoint.Type.NORMAL);
		Waypoint clump = waypoint(manager, Waypoint.Type.CLUMP);

		assertTrue(PartyNewWaypointPlacement.place(manager, enabledConfig(), waypoint, folder.getId(), true));
		assertTrue(PartyNewWaypointPlacement.place(manager, enabledConfig(), clump, folder.getId(), true));
		assertEquals(folder.getId(), manager.getFolderIdForWaypoint(waypoint.getId()));
		assertEquals(folder.getId(), manager.getFolderIdForWaypoint(clump.getId()));
	}

	@Test
	void excludesAutomaticAndContainerWaypoints() {
		WaypointManager manager = new WaypointManager();
		Waypoint folder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint death = waypoint(manager, Waypoint.Type.NORMAL);
		death.setDeathWaypoint(true);
		Waypoint supplyDrop = waypoint(manager, Waypoint.Type.NORMAL);
		supplyDrop.setAutoSupplyDrop(true);
		Waypoint autoPick = waypoint(manager, Waypoint.Type.NORMAL);
		autoPick.setAutoPickWaypoint(true);
		Waypoint group = manager.createEmptyGroup("Group", BlockPos.ZERO, 0xFFFFFF);

		assertFalse(PartyNewWaypointPlacement.place(manager, enabledConfig(), death, folder.getId(), true));
		assertFalse(PartyNewWaypointPlacement.place(manager, enabledConfig(), supplyDrop, folder.getId(), true));
		assertFalse(PartyNewWaypointPlacement.place(manager, enabledConfig(), autoPick, folder.getId(), true));
		assertFalse(PartyNewWaypointPlacement.place(manager, enabledConfig(), group, folder.getId(), true));
		assertNull(manager.getFolderIdForWaypoint(death.getId()));
		assertNull(manager.getFolderIdForWaypoint(supplyDrop.getId()));
		assertNull(manager.getFolderIdForWaypoint(autoPick.getId()));
		assertNull(manager.getFolderIdForWaypoint(group.getId()));
	}

	@Test
	void respectsSettingAndPartyEditPermission() {
		WaypointManager manager = new WaypointManager();
		Waypoint folder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		ModConfig config = enabledConfig();
		config.hopliteNewWaypointsToParty = false;
		Waypoint disabled = waypoint(manager, Waypoint.Type.NORMAL);
		Waypoint viewer = waypoint(manager, Waypoint.Type.NORMAL);

		assertFalse(PartyNewWaypointPlacement.place(manager, config, disabled, folder.getId(), true));
		assertFalse(PartyNewWaypointPlacement.place(manager, enabledConfig(), viewer, folder.getId(), false));
		assertNull(manager.getFolderIdForWaypoint(disabled.getId()));
		assertNull(manager.getFolderIdForWaypoint(viewer.getId()));
	}

	@Test
	void preservesAnExplicitGroupAlreadyInsideThePartyFolder() {
		WaypointManager manager = new WaypointManager();
		Waypoint folder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint group = manager.createEmptyGroup("Group", BlockPos.ZERO, 0xFFFFFF);
		Waypoint waypoint = waypoint(manager, Waypoint.Type.NORMAL);
		manager.addMemberToFolder(folder, group);
		manager.addMemberToGroup(group, waypoint);

		assertTrue(PartyNewWaypointPlacement.place(manager, enabledConfig(), waypoint, folder.getId(), true));
		assertEquals(group.getId(), manager.getGroupIdForWaypoint(waypoint.getId()));
		assertEquals(folder.getId(), manager.getFolderIdForWaypoint(group.getId()));
	}

	private static ModConfig enabledConfig() {
		ModConfig config = new ModConfig();
		config.hopliteEnabled = true;
		config.hoplitePartyManagement = true;
		config.hopliteNewWaypointsToParty = true;
		return config;
	}

	private static Waypoint waypoint(WaypointManager manager, Waypoint.Type type) {
		return manager.createWaypoint(BlockPos.ZERO, "", 0xFFFFFF, "minecraft:grass_block", false, type);
	}
}
