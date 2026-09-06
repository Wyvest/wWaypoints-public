package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FolderMemberControlsTest {
	@Test void onlySharedFolderOwnerCanChangeJoinedMemberRoles() {
		assertTrue(FolderMemberControls.roleEditable(false, true, false, false));
		assertFalse(FolderMemberControls.roleEditable(false, false, false, false));
		assertFalse(FolderMemberControls.roleEditable(false, true, true, false));
		assertFalse(FolderMemberControls.roleEditable(false, true, false, true));
	}
	@Test void partyRolesStayLockedForOwnersAndMembers() {
		assertFalse(FolderMemberControls.roleEditable(true, true, false, false));
		assertFalse(FolderMemberControls.roleEditable(true, false, false, false));
	}
	@Test void refreshedFolderInstanceKeepsConfirmedMemberAction() {
		assertTrue(FolderMemberControls.selectionUnchanged("folder-id", "folder-id"));
		assertFalse(FolderMemberControls.selectionUnchanged("folder-id", "different-id"));
		assertFalse(FolderMemberControls.selectionUnchanged("folder-id", null));
	}

	@Test
	void partyTransferVisibilityDoesNotRequireWaypointPresence() {
		assertTrue(FolderMemberControls.transferVisible(true, true, false, false, true));
		assertFalse(FolderMemberControls.transferVisible(true, true, true, false, true));
		assertFalse(FolderMemberControls.transferVisible(true, true, false, true, true));
	}
}
