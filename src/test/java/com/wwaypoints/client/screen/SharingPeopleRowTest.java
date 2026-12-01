package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SharingPeopleRowTest {
	@Test
	void partyRolesShowPatreonStatusForLeadersAndMembers() {
		assertEquals(0xFFFFC857, SharingPeopleRow.roleColor(true, true, false));
		assertEquals(0xFFFFC857, SharingPeopleRow.roleColor(false, true, true));
		assertEquals(0xFF9AA3B2, SharingPeopleRow.roleColor(true, false, false));
		assertEquals(0xFF9AA3B2, SharingPeopleRow.roleColor(false, false, true));
		assertEquals(UiTheme.textMuted(), SharingPeopleRow.roleColor(null, true, false));
	}
}
