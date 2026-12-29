package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class SharedFolderPeopleRosterTest {
	@Test void includesOnlyThisFoldersLiveOutgoingInvitationsAndDeduplicatesMembers() {
		var folder = new SharedFolderInfo("folder", "local", true);
		var rows = SharedFolderPeopleRoster.people(folder, "Owner", List.of("Joined"), List.of(
			invite("folder", "joined", 200), invite("folder", "Waiting", 200), invite("folder", "WAITING", 200),
			invite("other", "Wrong", 200), invite("folder", "Expired", 100), invite("folder", "Owner", 200)), 100);
		assertEquals(List.of("Joined", "Waiting"), rows.stream().map(SharedFolderPeopleRoster.Person::username).toList());
		assertFalse(rows.get(0).pending());
		assertTrue(rows.get(1).pending());
	}
	@Test void memberCannotSeeOwnersPrivateOutgoingInvitations() {
		assertTrue(SharedFolderPeopleRoster.people(new SharedFolderInfo("folder", "local", false), "Owner",
			List.of(), List.of(invite("folder", "Waiting", 200)), 100).isEmpty());
	}
	@Test void aRoleChangeAloneIsNoticedAndTheSameRolesAreNot() {
		var members = List.of("Bob", "Carol");
		var shown = Map.of("Bob", true, "Carol", false);
		assertTrue(SharedFolderPeopleRoster.rolesChanged(members, shown, Map.of("Bob", false, "Carol", false)));
		assertFalse(SharedFolderPeopleRoster.rolesChanged(members, shown, Map.of("bob", true, "carol", false)));
		assertFalse(SharedFolderPeopleRoster.rolesChanged(members, shown, Map.of("Carol", false)), "an unlisted member can edit");
		assertFalse(SharedFolderPeopleRoster.rolesChanged(members, shown, Map.of("Bob", true, "Carol", false, "Gone", false)));
	}
	@Test void aRoleStillBeingSentSurvivesARefresh() {
		var refreshed = Map.of("Bob", true, "Carol", true);
		assertFalse(SharedFolderPeopleRoster.canEdit(Map.of("bob", false), refreshed, "Bob"));
		assertTrue(SharedFolderPeopleRoster.canEdit(Map.of("bob", false), refreshed, "Carol"));
		assertTrue(SharedFolderPeopleRoster.canEdit(Map.of(), refreshed, "Bob"));
	}
	private static Invitation invite(String id, String recipient, long expiry) {
		return new Invitation(id, InvitationType.SHARED_FOLDER, InvitationDirection.OUTGOING, "Owner", recipient,
			"", "", "overworld", expiry, null);
	}
}
