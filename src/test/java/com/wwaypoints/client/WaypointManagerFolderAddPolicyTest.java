package com.wwaypoints.client;

import com.wwaypoints.client.sharing.SharedFolderDraftService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class WaypointManagerFolderAddPolicyTest {
	@Test
	void previewCheckAndCommitBothRejectNestingSpecialDraftRoot() {
		WaypointManager manager = new WaypointManager();
		Waypoint parent = manager.createEmptyFolder("Parent", 0xFFFFFF);
		Waypoint sharedDraft = manager.createEmptyFolder("Shared Folder", 0xFFFFFF);
		SharedFolderDraftService.mark(sharedDraft);

		assertFalse(manager.canAddMemberToFolder(parent, sharedDraft));
		assertFalse(manager.addMemberToFolder(parent, sharedDraft));
		assertFalse(manager.getFolderMembers(parent.getId()).contains(sharedDraft));
	}

	@Test
	void previewCheckAndCommitBothRejectFoldersInsideSystemFolder() {
		WaypointManager manager = new WaypointManager();
		Waypoint deaths = manager.createEmptyFolder("Deaths", 0xFFFFFF);
		deaths.setIconId("minecraft:structure_void");
		Waypoint ordinary = manager.createEmptyFolder("Ordinary", 0xFFFFFF);

		assertFalse(manager.canAddMemberToFolder(deaths, ordinary));
		assertFalse(manager.addMemberToFolder(deaths, ordinary));
	}
}
