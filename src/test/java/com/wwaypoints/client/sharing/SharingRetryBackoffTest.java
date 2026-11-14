package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class SharingRetryBackoffTest {
	@Test void transientFailuresWithoutRetryAfterPauseButPermanentErrorsDoNot() {
		for (int status : new int[]{408, 425, 500, 502, 503, 504}) {
			var backoff = new SharingRetryBackoff(() -> 0, () -> 0, () -> 0);
			var error = assertThrows(SharingApiClient.SharingApiException.class,
				() -> backoff.response(backoff.begin("a"), status, ""));
			assertEquals(status, error.statusCode());
			assertEquals(2_000, SharingRetryBackoff.retryAfterMillis(error));
			assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.begin("a"));
		}
		var backoff = new SharingRetryBackoff(() -> 0, () -> 0, () -> 0);
		for (int status : new int[]{400, 401, 403, 404, 409, 422, 501}) {
			backoff.response(backoff.begin("a"), status, "");
			assertEquals(0, backoff.remaining("a"));
		}
	}

	@Test void networkFailuresPauseWithoutTreatingCancellationOrStaleContextsAsOutages() {
		var backoff = new SharingRetryBackoff(() -> 0, () -> 0, () -> 0);
		var failure = new java.io.IOException("connection closed");
		var error = assertThrows(SharingApiClient.SharingApiException.class,
			() -> backoff.failure(backoff.begin("a"), new CompletionException(failure)));
		assertSame(failure, error.getCause());
		assertEquals(2_000, backoff.remaining("a"));
		backoff.failure(backoff.begin("b"), new CancellationException());
		assertEquals(0, backoff.remaining("b"));
		var stale = backoff.begin("b");
		backoff.invalidateRequests();
		assertThrows(CancellationException.class, () -> backoff.failure(stale, failure));
		assertEquals(0, backoff.remaining("b"));
		assertThrows(SharingApiClient.SharingApiException.class,
			() -> backoff.failure(backoff.begin("c"), new java.util.concurrent.TimeoutException()));
		assertEquals(2_000, backoff.remaining("c"));
	}

	@Test
	void parsesSecondsAndHttpDatesWithBoundedMalformedFallback() {
		long now = Instant.parse("2026-09-13T12:00:00Z").toEpochMilli();
		assertEquals(7_000, SharingRetryBackoff.parseRetryAfter("7", now));
		assertEquals(7_000, SharingRetryBackoff.parseRetryAfter("Sun, 13 Sep 2026 12:00:07 GMT", now));
		for (String value : new String[]{"", "-5", "invalid", "Sun, 13 Sep 2026 11:00:00 GMT"})
			assertEquals(0, SharingRetryBackoff.parseRetryAfter(value, now));
		assertEquals(86_400_000, SharingRetryBackoff.parseRetryAfter("99999999999999999999999999999", now));
	}

	@Test
	void honorsServerFloorAddsJitterAndDoesNotLetInflightSuccessClearPause() {
		var clock = new AtomicLong(100);
		var backoff = new SharingRetryBackoff(clock::get, () -> 0, () -> 0.5);
		var older = backoff.begin("a");
		var error = assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.response(backoff.begin("a"), 429, "7"));
		assertEquals(7_500, error.retryAfterMillis());
		assertEquals(429, error.statusCode());
		backoff.response(older, 200, "");
		assertEquals(7_500, backoff.remaining("a"));
		assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.begin("a"));
		assertDoesNotThrow(() -> backoff.begin("b"));
		clock.addAndGet(7_499);
		assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.begin("a"));
		clock.incrementAndGet();
		backoff.response(backoff.begin("a"), 200, "");
		assertEquals(0, backoff.remaining("a"));
	}

	@Test
	void repeatedBackpressureUsesBoundedExponentialDelayAndPlain503IsDistinct() {
		var clock = new AtomicLong();
		var backoff = new SharingRetryBackoff(clock::get, () -> 0, () -> 1);
		long previous = 0;
		for (int attempt = 0; attempt < 12; attempt++) {
			var error = assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.response(backoff.begin("a"), 503, "5"));
			assertTrue(error.retryAfterMillis() >= 5_000 && error.retryAfterMillis() <= 61_000);
			assertTrue(error.retryAfterMillis() >= previous);
			assertTrue(SharingRetryBackoff.isThrottled(new CompletionException(error)));
			previous = error.retryAfterMillis();
			clock.addAndGet(previous);
		}
		assertFalse(SharingRetryBackoff.isThrottled(new SharingApiClient.SharingApiException(503, "unavailable")));
		assertFalse(SharingRetryBackoff.isThrottled(new SharingApiClient.SharingApiException(409, "revision_conflict")));
		assertFalse(SharingRetryBackoff.isThrottled(null));
	}

	@Test
	void contextChangesInvalidateOutstandingWorkWithoutMovingCooldownToAnotherAccount() {
		var clock = new AtomicLong();
		var backoff = new SharingRetryBackoff(clock::get, () -> 0, () -> 0);
		var old = backoff.begin("old-account");
		backoff.invalidateRequests();
		assertThrows(CancellationException.class, () -> backoff.response(old, 429, "60"));
		assertEquals(0, backoff.remaining("old-account"));
		assertDoesNotThrow(() -> backoff.begin("new-account"));
		assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.response(backoff.begin("new-account"), 429, "60"));
		backoff.invalidateRequests();
		// Changing worlds cancels requests, not the authenticated account's server cooldown.
		assertEquals(60_000, backoff.remaining("new-account"));
		clock.addAndGet(60_000);
		assertDoesNotThrow(() -> backoff.begin("new-account"));
	}

	@Test void aLongTooManyRequestsRemainsARetryableThrottle() {
		int[] latched = {0};
		var backoff = new SharingRetryBackoff(() -> 0L, () -> 0L, () -> 0.0, () -> latched[0]++);
		var ticket = backoff.begin("account");
		var error = assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.response(ticket, 429, "3600"));
		assertEquals("sharing_rate_limited", error.errorCode());
		assertFalse(SharingRetryBackoff.isDeprecated(error));
		assertEquals(0, latched[0], "a long cooldown must not permanently block the release");
	}

	@Test void anOrdinaryRateLimitDoesNotLatchAnything() {
		int[] latched = {0};
		var backoff = new SharingRetryBackoff(() -> 0L, () -> 0L, () -> 0.0, () -> latched[0]++);
		for (String retryAfter : new String[]{"", "1", "30", "600", "3599"}) {
			var ticket = backoff.begin("account-" + retryAfter, false);
			var error = assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.response(ticket, 429, retryAfter));
			assertEquals("sharing_rate_limited", error.errorCode());
		}
		assertEquals(0, latched[0]);
	}

	@Test void a426AlsoClosesTheLaunchGate() {
		int[] latched = {0};
		var backoff = new SharingRetryBackoff(() -> 0L, () -> 0L, () -> 0.0, () -> latched[0]++);
		var ticket = backoff.begin("account");
		assertThrows(SharingApiClient.SharingApiException.class, () -> backoff.response(ticket, SharingRetryBackoff.DEPRECATED, ""));
		assertEquals(1, latched[0]);
	}
}
