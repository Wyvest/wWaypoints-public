package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WaypointPartyFolderActionsTest {
	@Test
	void onlyCurrentPartyFolderUsesLifecycleActions() {
		var manager = new WaypointManager();
		var partyFolder = manager.createEmptyFolder("Friends", 0xB15AE9);
		var ordinaryFolder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		var host = new PartySyncService.Info("party", "Host", true, List.of("Guest"), "active", 0,
			partyFolder.getId(), true, true, true, java.util.Map.of(), java.util.Map.of());
		var guest = new PartySyncService.Info("party", "Host", false, List.of("Guest"), "active", 0,
			partyFolder.getId(), true, true, true, java.util.Map.of(), java.util.Map.of());
		assertEquals("Disband", WaypointPartyFolderActions.actionLabel(partyFolder, host));
		assertEquals("Leave", WaypointPartyFolderActions.actionLabel(partyFolder, guest));
		assertEquals("Delete", WaypointPartyFolderActions.actionLabel(ordinaryFolder, host));
		assertEquals("Delete", WaypointPartyFolderActions.actionLabel(null, host));
	}

	@Test
	void folderRemovalOnlyClosesTheEditorStillShowingThatFolder() {
		var manager = new WaypointManager();
		var removed = manager.createEmptyFolder("Shared", 0xB15AE9);
		var other = manager.createEmptyFolder("Other", 0xB15AE9);
		assertTrue(WaypointPartyFolderActions.showsFolder(removed, removed.getId()));
		assertFalse(WaypointPartyFolderActions.showsFolder(other, removed.getId()));
		assertFalse(WaypointPartyFolderActions.showsFolder(null, removed.getId()), "a new waypoint draft has no selection");
	}

	@Test
	void durableFolderOwnerStopsSharingWhileRecipientLeaves() {
		assertEquals("Stop Sharing", WaypointPartyFolderActions.sharedActionLabel(
			new WaypointSharingService.SharedFolderInfo("remote", "local", true)));
		assertEquals("Leave", WaypointPartyFolderActions.sharedActionLabel(
			new WaypointSharingService.SharedFolderInfo("remote", "local", false)));
	}
}
