package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Funding is a property of the party; being able to use it now is a property of
 * whoever is asking. Conflating the two showed a guest a prompt to power a party
 * their friend had already powered, because the guest's own presence had not
 * registered on the party's network yet and the status read "waiting_for_host".
 */
class PartyPoweredStateTest {
	private static PartySyncService.Info party(String status, boolean canEdit) {
		return new PartySyncService.Info("party-id", "Host", false, List.of("Host", "Guest"), status,
			0L, null, true, true, true, canEdit, Map.of(), Map.of(), false, false);
	}

	@Test void aFundedPartyIsPoweredEvenWhenTheReaderIsNotYetActive() {
		for (String status : new String[]{"waiting_for_host", "host_offline", "active"}) {
			assertTrue(party(status, true).powered(),
				"status " + status + " must not hide that the party is funded");
		}
	}

	@Test void anUnfundedPartyIsNotPoweredHoweverItReads() {
		for (String status : new String[]{"access_paused", "waiting_for_host", "active"}) {
			assertFalse(party(status, false).powered(),
				"status " + status + " must not imply funding");
		}
	}

	@Test void activeStillMeansTheReaderCanUseItNow() {
		assertTrue(party("active", true).active());
		// Funded but the reader is not active yet: usable later, already paid for.
		assertFalse(party("waiting_for_host", true).active());
		assertTrue(party("waiting_for_host", true).powered());
	}

	@Test void accessPausedIsTheOnlyStatusThatMeansPayForIt() {
		// The distinction that matters: access_paused is the requester being able
		// to see the party but nobody funding it, which is the one case where
		// asking for payment is right.
		assertFalse(party("access_paused", false).powered());
		assertTrue(party("access_paused", true).powered());
	}
}
