package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService.*;
import org.junit.jupiter.api.Test;
import java.util.List;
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
	private static Invitation invite(String id, String recipient, long expiry) {
		return new Invitation(id, InvitationType.SHARED_FOLDER, InvitationDirection.OUTGOING, "Owner", recipient,
			"", "", "overworld", expiry, null);
	}
}
