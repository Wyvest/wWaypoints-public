package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class SharingLaunchGateTest {
	private final AtomicLong now = new AtomicLong(1_000_000L);
	private final List<CompletableFuture<SharingLaunchGate.Verdict>> probes = new ArrayList<>();
	private final AtomicInteger notices = new AtomicInteger();
	private java.util.function.Consumer<String> previousSink;

	private SharingLaunchGate gate() {
		return new SharingLaunchGate(() -> {
			var probe = new CompletableFuture<SharingLaunchGate.Verdict>();
			probes.add(probe);
			return probe;
		}, now::get, () -> 0.0);
	}

	@BeforeEach void captureNotices() {
		previousSink = SharingLaunchGate.deprecationSink;
		SharingLaunchGate.deprecationSink = text -> notices.incrementAndGet();
	}

	@AfterEach void restoreNotices() { SharingLaunchGate.deprecationSink = previousSink; }

	@Test void everythingStaysClosedUntilTheBackendHasAnswered() {
		var gate = gate();
		assertFalse(gate.open());
		assertEquals(1, probes.size());
		// Repeated ticks while the check is in flight must not start more checks.
		for (int i = 0; i < 100; i++) assertFalse(gate.open());
		assertEquals(1, probes.size(), "more than one check in flight");
		assertFalse(gate.deprecated());
		probes.get(0).complete(new SharingLaunchGate.Verdict(false, 0));
		assertTrue(gate.open());
		assertEquals(1, probes.size(), "an answered gate must not ask again this launch");
		assertEquals(0, notices.get());
	}

	@Test void aDeprecatedReleaseNeverOpensAndSaysSoOnce() {
		var gate = gate();
		gate.open();
		probes.get(0).complete(new SharingLaunchGate.Verdict(true, 0));
		for (int i = 0; i < 50; i++) {
			now.addAndGet(3_600_000L);
			assertFalse(gate.open(), "a deprecated release was let through");
		}
		assertTrue(gate.deprecated());
		assertEquals(1, probes.size(), "a deprecated release must not keep asking");
		assertEquals(1, notices.get(), "the player is told once, not on every tick");
		var error = assertThrows(SharingApiClient.SharingApiException.class, gate::require);
		assertTrue(SharingRetryBackoff.isDeprecated(error));
	}

	@Test void aFailedCheckIsRetriedWithBackoffAndNeverTreatedAsPermission() {
		var gate = gate();
		gate.open();
		probes.get(0).completeExceptionally(new SharingLaunchGate.ProbeFailure("status 503", 0));
		assertFalse(gate.open(), "an unanswered check let a request through");
		assertEquals(1, probes.size(), "retried at once instead of backing off");
		now.addAndGet(2_000L);
		assertFalse(gate.open());
		assertEquals(2, probes.size());
		probes.get(1).completeExceptionally(new SharingLaunchGate.ProbeFailure("status 503", 0));
		// The wait grows with each failure (the test's fixed jitter halves it: 1s, then 2s).
		now.addAndGet(1_900L);
		assertFalse(gate.open());
		assertEquals(2, probes.size(), "second retry came as fast as the first");
		now.addAndGet(200L);
		gate.open();
		assertEquals(3, probes.size());
		var error = assertThrows(SharingApiClient.SharingApiException.class, gate::require);
		assertFalse(SharingRetryBackoff.isDeprecated(error), "an unanswered check is not a deprecation");
	}

	@Test void aRateLimitedCheckWaitsOutItsRetryAfter() {
		var gate = gate();
		gate.open();
		probes.get(0).completeExceptionally(new SharingLaunchGate.ProbeFailure("status 429", 90_000L));
		now.addAndGet(89_999L);
		gate.open();
		assertEquals(1, probes.size(), "asked again inside the Retry-After");
		now.addAndGet(2L);
		gate.open();
		assertEquals(2, probes.size());
	}

	@Test void aThrowingProbeIsAFailureNotACrash() {
		var gate = new SharingLaunchGate(() -> { throw new IllegalStateException("no network stack"); }, now::get, () -> 0.0);
		assertFalse(gate.open());
		assertFalse(gate.deprecated());
		now.addAndGet(10_000L);
		assertFalse(gate.open());
	}

	@Test void aLaterRefusalLatchesTheSameWayAsALaunchCheck() {
		var gate = gate();
		gate.open();
		probes.get(0).complete(new SharingLaunchGate.Verdict(false, 0));
		assertTrue(gate.open());
		gate.markDeprecated();
		assertFalse(gate.open());
		assertTrue(gate.deprecated());
		assertEquals(1, notices.get());
		gate.markDeprecated();
		assertEquals(1, notices.get());
	}

	@Test void nothingIsPersistedSoTheNextLaunchAsksAgain() {
		var first = gate();
		first.open();
		probes.get(0).complete(new SharingLaunchGate.Verdict(true, 0));
		var second = gate();
		assertFalse(second.deprecated(), "deprecation leaked across launches");
		second.open();
		assertEquals(2, probes.size());
	}

	@Test void verdictsAreReadFromTheStatusResponse() {
		assertFalse(SharingLaunchGate.verdict(200, "", "{\"api\":3,\"deprecated\":false}").deprecated());
		assertTrue(SharingLaunchGate.verdict(200, "3600", "{\"api\":3,\"deprecated\":true,\"retry_after_seconds\":3600}").deprecated());
		assertTrue(SharingLaunchGate.verdict(SharingRetryBackoff.DEPRECATED, "", "").deprecated());
		// A backend that predates the check has nothing to deprecate this release with.
		assertFalse(SharingLaunchGate.verdict(404, "", "").deprecated());
		for (int status : new int[]{429, 500, 502, 503, 504, 401, 403}) {
			var failure = assertThrows(SharingLaunchGate.ProbeFailure.class, () -> SharingLaunchGate.verdict(status, "7", ""));
			assertEquals(7_000L, failure.retryAfterMillis());
		}
		assertThrows(SharingLaunchGate.ProbeFailure.class, () -> SharingLaunchGate.verdict(200, "", "not json"));
		assertThrows(SharingLaunchGate.ProbeFailure.class, () -> SharingLaunchGate.verdict(200, "", "[]"));
		// A missing field reads as served, since the answer was otherwise well formed.
		assertFalse(SharingLaunchGate.verdict(200, "", "{\"api\":3}").deprecated());
	}

	@Test void theCheckGoesToTheV3StatusRoute() {
		assertEquals("/api/v3/client/status", SharingLaunchGate.statusUri().getPath());
	}
}
