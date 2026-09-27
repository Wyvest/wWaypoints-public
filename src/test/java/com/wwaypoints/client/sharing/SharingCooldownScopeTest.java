package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The sharing cooldown is keyed per account, so anything that throttles arms it
 * for every call that account makes. That is right for traffic sent on a timer
 * and wrong for something a person just clicked: a throttled presence heartbeat
 * refused folder creation locally, with no request leaving the machine, and
 * reported "Sharing is busy, try again in 5 seconds" on a genuine first attempt.
 * A timeout is recorded as a 503, so one slow create also poisoned later
 * attempts with "sharing is temporarily unavailable".
 */
class SharingCooldownScopeTest {
	private static final String KEY = "https://backend.example/\u0000token";

	private static SharingRetryBackoff paused(AtomicLong clock, int status) {
		var backoff = new SharingRetryBackoff(clock::get, () -> 0L, () -> 0.0);
		var ticket = backoff.begin(KEY);
		// Arm the cooldown the way a throttled heartbeat would.
		assertThrows(RuntimeException.class, () -> backoff.response(ticket, status, "5"));
		assertTrue(backoff.remaining(KEY) > 0, "the cooldown should be armed");
		return backoff;
	}

	@Test void timedTrafficStillHonoursTheCooldown() {
		var clock = new AtomicLong(1_000L);
		var backoff = paused(clock, 429);
		assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.begin(KEY),
			"a heartbeat must keep backing off");
		assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.begin(KEY, true));
	}

	@Test void aDeliberateActionIsAllowedToAsk() {
		var clock = new AtomicLong(1_000L);
		var backoff = paused(clock, 429);
		assertDoesNotThrow(() -> backoff.begin(KEY, false),
			"a button press must not be refused locally because a heartbeat was throttled");
		// Arming is untouched: the cooldown still applies to timed traffic.
		assertTrue(backoff.remaining(KEY) > 0);
	}

	@Test void aTimeoutRecordedAsUnavailableAlsoDoesNotBlockAnAction() {
		var clock = new AtomicLong(1_000L);
		var backoff = paused(clock, 503);
		assertDoesNotThrow(() -> backoff.begin(KEY, false));
	}

	@Test void writesAreUserInitiatedExceptTheOnesSentOnATimer() {
		for (String path : new String[]{"folders/create", "party/create", "party/invite",
			"folders/update", "invitations/respond", "party/power-free"}) {
			assertTrue(SharingHttpTransport.userInitiated(path, "POST"), path + " is a button somebody pressed");
		}
		// The two the client sends on its own schedule.
		assertFalse(SharingHttpTransport.userInitiated("presence", "POST"));
		assertFalse(SharingHttpTransport.userInitiated("presence/disconnect", "POST"));
		assertFalse(SharingHttpTransport.userInitiated("client/activity", "POST"));
	}

	@Test void readsAreTreatedAsTimedTraffic() {
		for (String method : new String[]{"GET", "DELETE", "PUT"}) {
			assertFalse(SharingHttpTransport.userInitiated("folders", method),
				method + " must not bypass the cooldown");
		}
		// A null path must not throw, and must not be mistaken for an action.
		assertDoesNotThrow(() -> SharingHttpTransport.userInitiated(null, "POST"));
		assertTrue(SharingHttpTransport.userInitiated(null, "POST"),
			"an unknown write is treated as deliberate rather than silently throttled");
	}

	@Test void aSuccessfulDeliberateActionStillClearsTheCooldown() {
		var clock = new AtomicLong(1_000L);
		var backoff = paused(clock, 429);
		clock.set(2_000L);
		var ticket = backoff.begin(KEY, false);
		clock.set(20_000L);
		backoff.response(ticket, 200, "");
		assertEquals(0L, backoff.remaining(KEY), "a success after the cooldown expired should clear it");
	}
}
