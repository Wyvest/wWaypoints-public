package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import java.util.List;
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

	@Test void anOpenRoleMenuClosesWhenSomebodyElseMovesIntoItsRow() {
		String bob = FolderMemberControls.rowMember("folder", List.of("Owner", "Bob", "Carol"), 1);
		String carol = FolderMemberControls.rowMember("folder", List.of("Owner", "Carol"), 1);
		assertTrue(FolderMemberControls.roleMenuOutdated(true, bob, carol));
		assertTrue(FolderMemberControls.roleMenuOutdated(true, bob, FolderMemberControls.rowMember("other", List.of("Owner", "Bob"), 1)));
		assertTrue(FolderMemberControls.roleMenuOutdated(true, bob, FolderMemberControls.rowMember("folder", List.of("Owner"), 1)));
		assertFalse(FolderMemberControls.roleMenuOutdated(false, bob, carol), "nothing is open");
	}
	@Test void aRefreshThatKeepsTheMemberKeepsTheRoleMenuOpen() {
		String bob = FolderMemberControls.rowMember("folder", List.of("Owner", "Bob"), 1);
		assertFalse(FolderMemberControls.roleMenuOutdated(true, bob,
			FolderMemberControls.rowMember("folder", List.of("Owner", "bob", "Carol"), 1)));
	}

	@Test
	void partyTransferVisibilityDoesNotRequireWaypointPresence() {
		assertTrue(FolderMemberControls.transferVisible(true, true, false, false, true));
		assertFalse(FolderMemberControls.transferVisible(true, true, true, false, true));
		assertFalse(FolderMemberControls.transferVisible(true, true, false, true, true));
	}
}
