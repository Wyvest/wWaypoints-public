package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 426 Upgrade Required is the registered status for "this client is too old".
 * 0.8.0 did not recognise it: the Retry-After went unread and it retried on its
 * normal schedule, which took arrival rate from roughly 800 requests a second to
 * 5,856 when the cutoff first went live. A deprecation signal has to be
 * understood by the version being deprecated, so this ships before it is used.
 */
class ClientDeprecationSignalTest {
	private static final String KEY = "https://backend.example/\u0000token";
	private final List<String> notices = new ArrayList<>();

	@AfterEach void restore() { SharingRetryBackoff.deprecationSink = null; }

	private SharingRetryBackoff backoff(AtomicLong clock) {
		SharingRetryBackoff.deprecationSink = notices::add;
		return new SharingRetryBackoff(clock::get, () -> 0L, () -> 0.0);
	}

	@Test void aDeprecationArmsTheCooldownForTheFullHour() {
		var clock = new AtomicLong(1_000L);
		var backoff = backoff(clock);
		var ticket = backoff.begin(KEY);
		assertThrows(SharingApiClient.SharingApiException.class,
			() -> backoff.response(ticket, SharingRetryBackoff.DEPRECATED, "3600"));
		// The whole point: an hour of silence, not the two-second fallback.
		assertTrue(backoff.remaining(KEY) >= 3_600_000L,
			"expected the full hour, got " + backoff.remaining(KEY));
	}

	@Test void aDeprecationIsReportedAsOutdatedRatherThanBusy() {
		var clock = new AtomicLong(1_000L);
		var backoff = backoff(clock);
		var ticket = backoff.begin(KEY);
		var error = assertThrows(SharingApiClient.SharingApiException.class,
			() -> backoff.response(ticket, SharingRetryBackoff.DEPRECATED, "3600"));

		assertTrue(SharingRetryBackoff.isDeprecated(error));
		assertEquals("client_outdated", error.errorCode());
		// "Sharing is busy, try again in N seconds" would be a lie the player acts
		// on: waiting will never make this succeed.
		assertEquals(SharingFailureMessages.OUTDATED, SharingFailureMessages.message(error));
	}

	@Test void thePlayerIsToldOnceRatherThanLeftGuessing() {
		var clock = new AtomicLong(1_000L);
		var backoff = backoff(clock);
		var ticket = backoff.begin(KEY);
		assertThrows(RuntimeException.class,
			() -> backoff.response(ticket, SharingRetryBackoff.DEPRECATED, "3600"));
		assertEquals(List.of(SharingFailureMessages.OUTDATED), notices);
	}

	@Test void anOrdinaryThrottleIsNotADeprecation() {
		var clock = new AtomicLong(1_000L);
		var backoff = backoff(clock);
		var ticket = backoff.begin(KEY);
		var error = assertThrows(SharingApiClient.SharingApiException.class,
			() -> backoff.response(ticket, 429, "5"));
		assertFalse(SharingRetryBackoff.isDeprecated(error));
		assertTrue(notices.isEmpty(), "a passing throttle must not claim the client is outdated");
		assertTrue(SharingFailureMessages.message(error).startsWith("Sharing is busy"));
	}

	// 429 remains what the backend must use for 0.8.0, which cannot read 426.
	@Test void aThrottleStillBacksOffSoTheCurrentCutoffKeepsWorking() {
		var clock = new AtomicLong(1_000L);
		var backoff = backoff(clock);
		var ticket = backoff.begin(KEY);
		assertThrows(RuntimeException.class, () -> backoff.response(ticket, 429, "3600"));
		assertTrue(backoff.remaining(KEY) >= 3_600_000L);
	}
}
