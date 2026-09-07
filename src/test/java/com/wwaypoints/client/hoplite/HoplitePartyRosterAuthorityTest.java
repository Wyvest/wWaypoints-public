package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HoplitePartyRosterAuthorityTest {
	@Test
	void membershipChatInvalidatesEarlierCompleteRoster() {
		HoplitePartyRosterAuthority authority = new HoplitePartyRosterAuthority();
		authority.observed(10_000L);
		assertTrue(authority.fresh(20_000L));

		authority.invalidate();
		assertFalse(authority.fresh(20_001L));
		assertTrue(HoplitePartyRosterSync.staleFolderMember(
			Set.of("host"), "host", List.of("guest"), authority.fresh(20_001L)).isEmpty());
	}

	@Test
	void completeRosterExpiresAfterReconciliationWindow() {
		HoplitePartyRosterAuthority authority = new HoplitePartyRosterAuthority();
		authority.observed(10_000L);
		assertTrue(authority.fresh(100_000L));
		assertFalse(authority.fresh(100_001L));
	}
}
