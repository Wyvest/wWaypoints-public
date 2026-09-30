package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The party roster read is a fallback, not the mechanism. A party-scope hint on
 * the event stream reaches requestImmediateSync, which calls
 * PartyLocalPresence.request() and forces a read within two seconds, so the
 * interval only matters for clients with no stream. Ungated at thirty seconds it
 * was the largest remaining periodic load in the client.
 */
class PartyPresenceIntervalTest {
	@Test void theFallbackWidensToTheStreamBackstopWhenConnected() {
		// The same relationship the folder and party syncs already use.
		assertEquals(SharingLiveConnection.SAFETY_REFRESH_MS, 300_000L);
		assertTrue(SharingLiveConnection.SAFETY_REFRESH_MS >= PartyLocalPresence.REFRESH_MS * 10,
			"a live stream should reduce this read by an order of magnitude, not trim it");
	}

	@Test void theDisconnectedFallbackStaysInsideTheServerLivenessWindow() {
		// With no stream this read is how a peer's presence is noticed, so it has
		// to stay inside the window the backend treats as online.
		assertTrue(PartyLocalPresence.REFRESH_MS < 45_000L,
			"the disconnected fallback must stay inside the 45s liveness window");
	}
}
