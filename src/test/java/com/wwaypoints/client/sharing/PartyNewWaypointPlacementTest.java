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

		assertTrue(place(manager, waypoint, folder, true));
		assertTrue(place(manager, clump, folder, true));
		String personalFolderId = manager.getFolderIdForWaypoint(waypoint.getId());
		assertEquals(folder.getId(), manager.getFolderIdForWaypoint(personalFolderId));
		assertEquals("LocalPlayer", manager.getById(personalFolderId).getName());
		assertEquals(personalFolderId, manager.getFolderIdForWaypoint(clump.getId()));
		assertEquals(1, manager.getFolderMembers(folder.getId()).stream()
			.filter(member -> member.getType() == Waypoint.Type.FOLDER).count());
	}

	@Test
	void createsPersonalFolderWithRememberedColor() {
		WaypointManager manager = new WaypointManager();
		Waypoint partyFolder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint waypoint = waypoint(manager, Waypoint.Type.NORMAL);
		ModConfig config = enabledConfig();
		config.hoplitePartyPersonalFolderColor = 0x2468AC;

		assertTrue(PartyNewWaypointPlacement.place(
			manager, config, waypoint, partyFolder.getId(), true, "LocalPlayer"
		));

		Waypoint personalFolder = manager.getById(manager.getFolderIdForWaypoint(waypoint.getId()));
		assertEquals(0x2468AC, personalFolder.getColor());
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

		assertFalse(place(manager, death, folder, true));
		assertFalse(place(manager, supplyDrop, folder, true));
		assertFalse(place(manager, autoPick, folder, true));
		assertFalse(place(manager, group, folder, true));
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

		assertFalse(PartyNewWaypointPlacement.place(manager, config, disabled, folder.getId(), true, "LocalPlayer"));
		assertFalse(place(manager, viewer, folder, false));
		assertNull(manager.getFolderIdForWaypoint(disabled.getId()));
		assertNull(manager.getFolderIdForWaypoint(viewer.getId()));
	}

	@Test
	void movesAnExplicitGroupIntoThePersonalFolder() {
		WaypointManager manager = new WaypointManager();
		Waypoint folder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint group = manager.createEmptyGroup("Group", BlockPos.ZERO, 0xFFFFFF);
		Waypoint waypoint = waypoint(manager, Waypoint.Type.NORMAL);
		manager.addMemberToFolder(folder, group);
		manager.addMemberToGroup(group, waypoint);

		assertTrue(place(manager, waypoint, folder, true));
		assertEquals(group.getId(), manager.getGroupIdForWaypoint(waypoint.getId()));
		String personalFolderId = manager.getFolderIdForWaypoint(group.getId());
		assertEquals(folder.getId(), manager.getFolderIdForWaypoint(personalFolderId));
		assertEquals("LocalPlayer", manager.getById(personalFolderId).getName());
	}

	@Test
	void doesNotMoveAnExistingLocalGroupIntoParty() {
		WaypointManager manager = new WaypointManager();
		Waypoint partyFolder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint group = manager.createEmptyGroup("Local Group", BlockPos.ZERO, 0xFFFFFF);
		Waypoint existing = waypoint(manager, Waypoint.Type.NORMAL);
		Waypoint created = waypoint(manager, Waypoint.Type.NORMAL);
		manager.addMemberToGroup(group, existing);
		manager.addMemberToGroup(group, created);

		assertFalse(place(manager, created, partyFolder, true));
		assertNull(manager.getFolderIdForWaypoint(group.getId()));
		assertEquals(group.getId(), manager.getGroupIdForWaypoint(existing.getId()));
		assertEquals(group.getId(), manager.getGroupIdForWaypoint(created.getId()));
		assertTrue(manager.getFolderMembers(partyFolder.getId()).isEmpty());
	}

	@Test
	void remembersOnlyTheLocalPlayersDirectPartySubfolderColor() {
		WaypointManager manager = new WaypointManager();
		Waypoint partyFolder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint mine = manager.createEmptyFolder("LocalPlayer", 0x13579B);
		Waypoint theirs = manager.createEmptyFolder("OtherPlayer", 0xABCDEF);
		manager.addMemberToFolder(partyFolder, mine);
		manager.addMemberToFolder(partyFolder, theirs);
		ModConfig config = enabledConfig();

		assertFalse(PartyPersonalFolderService.rememberEditedColor(
			manager, config, java.util.List.of(theirs), partyFolder.getId(), "LocalPlayer"
		));
		assertTrue(PartyPersonalFolderService.rememberEditedColor(
			manager, config, java.util.List.of(mine), partyFolder.getId(), "LocalPlayer"
		));
		assertEquals(0x13579B, config.hoplitePartyPersonalFolderColor);
		assertFalse(PartyPersonalFolderService.rememberEditedColor(
			manager, config, java.util.List.of(mine), partyFolder.getId(), "LocalPlayer"
		));
	}

	@Test
	void personalFolderMetadataBelongsOnlyToItsNamedPlayer() {
		WaypointManager manager = new WaypointManager();
		Waypoint partyFolder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint mine = manager.createEmptyFolder("LocalPlayer", 0x13579B);
		Waypoint theirs = manager.createEmptyFolder("OtherPlayer", 0xABCDEF);
		Waypoint nestedWaypoint = waypoint(manager, Waypoint.Type.NORMAL);
		manager.addMemberToFolder(partyFolder, mine);
		manager.addMemberToFolder(partyFolder, theirs);
		manager.addMemberToFolder(theirs, nestedWaypoint);

		java.util.List<String> members = java.util.List.of("LocalPlayer", "OtherPlayer");
		assertTrue(PartyPersonalFolderService.isPersonalFolder(
			manager, mine, partyFolder.getId(), "PartyOwner", members
		));
		assertTrue(PartyPersonalFolderService.canEditFolderMetadata(
			manager, mine, partyFolder.getId(), "localplayer", "PartyOwner", members));
		assertFalse(PartyPersonalFolderService.canEditFolderMetadata(
			manager, theirs, partyFolder.getId(), "LocalPlayer", "PartyOwner", members));
		assertTrue(PartyPersonalFolderService.canEditFolderMetadata(
			manager, nestedWaypoint, partyFolder.getId(), "LocalPlayer", "PartyOwner", members));
	}

	@Test
	void ordinaryUsernameShapedFolderIsNotPersonalWithoutARosterMatch() {
		WaypointManager manager = new WaypointManager();
		Waypoint partyFolder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint ordinary = manager.createEmptyFolder("Stuff", 0x13579B);
		manager.addMemberToFolder(partyFolder, ordinary);

		assertFalse(PartyPersonalFolderService.isPersonalFolder(
			manager, ordinary, partyFolder.getId(), "PartyOwner", java.util.List.of("LocalPlayer")
		));
		assertTrue(PartyPersonalFolderService.canEditFolderMetadata(
			manager, ordinary, partyFolder.getId(), "LocalPlayer", "PartyOwner", java.util.List.of("LocalPlayer")
		));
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

	private static boolean place(WaypointManager manager, Waypoint waypoint, Waypoint folder, boolean canEdit) {
		return PartyNewWaypointPlacement.place(
			manager, enabledConfig(), waypoint, folder.getId(), canEdit, "LocalPlayer"
		);
	}
}
