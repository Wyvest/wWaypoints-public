package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SharedFolderPeopleUpdatesTest {
	@Test
	void acknowledgedPermissionAndRemovalUpdateTheRosterImmediately() {
		var people = new WaypointSharingService.FolderPeople(
			"Owner", List.of("Guest", "Other"), true, true, Map.of("Guest", true, "Other", true));

		people = SharedFolderPeopleUpdates.withPermission(people, "guest", false);
		assertEquals(Boolean.FALSE, people.memberPermissions().get("guest"));
		people = SharedFolderPeopleUpdates.withoutMember(people, "GUEST");
		assertEquals(List.of("Other"), people.members());
		assertEquals(Map.of("Other", true), people.memberPermissions());
	}
}
