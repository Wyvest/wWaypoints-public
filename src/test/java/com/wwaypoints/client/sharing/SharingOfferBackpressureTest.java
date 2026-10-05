package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class SharingOfferBackpressureTest {
	@Test void offerRefreshHonorsServerDelayAndRecoversOnceWithoutPollingAfterSuccess() {
		for (int status : List.of(429, 503)) {
			var fixture = new Fixture();
			fixture.service.refresh();
			fixture.replies.get(0).completeExceptionally(throttle(status, 600_000));
			fixture.advance(599_999);
			fixture.service.refresh();
			assertEquals(1, fixture.paths.size());
			fixture.advance(1);
			assertEquals(1, fixture.paths.size(), "Elapsed time must never replay the request");
			fixture.service.refresh();
			assertEquals(List.of("offers", "offers"), fixture.paths);
			fixture.replies.get(1).complete(offer(2));
			assertEquals(2, fixture.service.snapshot().revision());
			assertEquals("", fixture.service.statusMessage());
			fixture.advance(600_000);
			fixture.service.refresh();
			assertEquals(2, fixture.paths.size(), "Successful reads never create a timer");
		}
	}

	@Test void failedPolicyReadKeepsLastKnownOfferAndStopsAfterThreeAttempts() {
		var fixture = new Fixture();
		fixture.service.refresh();
		fixture.replies.get(0).complete(offer(7));
		fixture.service.reload();
		for (int i = 1; i <= 3; i++) {
			fixture.replies.get(i).completeExceptionally(throttle(503, 60_000));
			assertEquals(7, fixture.service.snapshot().revision(), "Network failure is not a disabled policy");
			assertTrue(fixture.service.statusMessage().contains(i < 3 ? "Waiting" : "Reopen"));
			fixture.advance(60_000);
			fixture.service.refresh();
		}
		assertEquals(4, fixture.paths.size());
		fixture.advance(600_000);
		fixture.service.refresh();
		assertEquals(4, fixture.paths.size(), "Leaving the popup open cannot create unbounded requests");
		fixture.service.reload();
		assertEquals(5, fixture.paths.size(), "Reopening explicitly grants a new bounded read demand");
		fixture.replies.get(4).complete(offer(8));
		assertEquals("", fixture.service.statusMessage());
	}

	@Test void connectionFailuresUseBoundedRecoveryAndDisabledPolicyRemainsAuthoritative() {
		var fixture = new Fixture();
		fixture.service.refresh();
		fixture.replies.get(0).completeExceptionally(new java.io.IOException("offline"));
		fixture.advance(4_999);
		fixture.service.refresh();
		assertEquals(1, fixture.paths.size());
		fixture.advance(1);
		fixture.service.refresh();
		fixture.replies.get(1).complete(new SharingHttpTransport.Response(200, """
			{"party_promotion_enabled":false,"party_promotion_active":false,"party_promotion_expires_on":"",
			"patreon_trial_available":false,"credits_enabled":true,"revision":3}
			""", Map.of()));
		assertFalse(fixture.service.snapshot().partyAvailable());
		assertEquals("", fixture.service.statusMessage());
		fixture.advance(600_000);
		fixture.service.refresh();
		assertEquals(2, fixture.paths.size(), "Disabled is valid policy, not a failed read to retry");
	}

	@Test void invalidPolicyAndDeprecatedClientsDoNotAutomaticallyRetry() {
		for (Throwable failure : List.of(new IllegalArgumentException("invalid policy"),
			new SharingApiClient.SharingApiException(429, "client_outdated", 60_000))) {
			var fixture = new Fixture();
			fixture.service.refresh();
			fixture.replies.get(0).completeExceptionally(failure);
			fixture.advance(600_000);
			fixture.service.refresh();
			assertEquals(1, fixture.paths.size());
			assertTrue(fixture.service.statusMessage().contains("Reopen"));
		}
	}

	@Test void queuedOfferRetryCannotFollowAccountIntoANewSession() {
		var fixture = new Fixture();
		fixture.service.refresh();
		fixture.replies.get(0).completeExceptionally(throttle(503, 60_000));
		fixture.account.set("second");
		fixture.service.refresh();
		fixture.replies.get(1).complete(offer(2));
		fixture.advance(600_000);
		fixture.service.refresh();
		assertEquals(2, fixture.paths.size());
		assertEquals("", fixture.service.statusMessage());
	}

	@Test void pendingRefreshIsCoalescedAndSuccessNeverCreatesATimer() {
		var fixture = new Fixture();
		fixture.service.refresh();
		fixture.advance(60_000);
		fixture.service.reload();
		assertEquals(1, fixture.paths.size());
		fixture.service.invalidate();
		fixture.replies.get(0).completeExceptionally(throttle(429, 60_000));
		fixture.advance(59_999);
		fixture.service.refresh();
		assertEquals(1, fixture.paths.size(), "Even invalidated replies must retain backend backpressure");
		fixture.advance(1);
		fixture.service.refresh();
		fixture.replies.get(1).complete(offer(2));
		fixture.advance(600_000);
		fixture.service.refresh();
		assertEquals(2, fixture.paths.size());
		fixture.service.invalidate();
		fixture.service.refresh();
		assertEquals(3, fixture.paths.size());
	}

	@Test void staleOfferAndThrottleCannotChangeNewAccountsState() {
		var fixture = new Fixture();
		fixture.service.refresh();
		fixture.account.set("second");
		fixture.service.refresh();
		fixture.replies.get(1).complete(offer(2));
		fixture.replies.get(0).completeExceptionally(throttle(503, 600_000));
		assertEquals(2, fixture.service.snapshot().revision());
		fixture.advance(30_000);
		fixture.service.refresh();
		assertEquals(2, fixture.paths.size());
		fixture.service.reload();
		assertEquals(3, fixture.paths.size());
		fixture.account.set("");
		fixture.replies.get(2).complete(offer(3));
		assertFalse(fixture.service.snapshot().enabled());
		fixture.service.refresh();
		assertEquals(3, fixture.paths.size(), "Signed-out UI must never authenticate or fetch");
	}

	@Test void changeDuringPendingReadIsRetainedUntilOneReplacementRead() {
		var fixture = new Fixture();
		fixture.service.refresh();
		fixture.service.invalidate();
		fixture.service.refresh();
		assertEquals(1, fixture.paths.size());
		fixture.replies.get(0).complete(offer(1));
		assertEquals(0, fixture.service.snapshot().revision(), "A pre-change reply is discarded");
		fixture.service.refresh();
		assertEquals(2, fixture.paths.size());
		fixture.replies.get(1).complete(offer(2));
		fixture.advance(600_000);
		fixture.service.refresh();
		assertEquals(2, fixture.paths.size());
		assertEquals(2, fixture.service.snapshot().revision());
	}

	@Test void powerBackpressureFailsWithoutReplayAndRequiresExplicitRetry() {
		var fixture = new Fixture();
		var initial = fixture.power();
		fixture.replies.get(0).completeExceptionally(throttle(503, 90_000));
		assertThrows(CompletionException.class, initial::join);
		assertThrows(CompletionException.class, () -> fixture.power().join());
		assertEquals(1, fixture.paths.size());
		fixture.advance(90_000);
		assertEquals(1, fixture.paths.size());
		fixture.power();
		assertEquals(List.of("party/power-free", "party/power-free"), fixture.paths);
	}

	@Test void accountChangeClearsPowerCooldownAndRejectsOldSuccess() {
		var fixture = new Fixture();
		var initial = fixture.power();
		fixture.account.set("second");
		fixture.replies.get(0).complete(new SharingHttpTransport.Response(200, "{}", Map.of()));
		assertThrows(CompletionException.class, initial::join);
		var second = fixture.power();
		fixture.replies.get(1).completeExceptionally(throttle(429, 90_000));
		assertThrows(CompletionException.class, second::join);
		fixture.account.set("third");
		fixture.power();
		assertEquals(3, fixture.paths.size());
	}

	@Test void olderConcurrentPowerCompletionCannotShortenBackpressure() {
		var fixture = new Fixture();
		fixture.power();
		fixture.power();
		fixture.power();
		fixture.replies.get(0).completeExceptionally(throttle(429, 90_000));
		fixture.replies.get(1).completeExceptionally(throttle(503, 1_000));
		fixture.replies.get(2).completeExceptionally(new IllegalStateException("offline"));
		fixture.advance(30_000);
		assertThrows(CompletionException.class, () -> fixture.power().join());
		assertEquals(3, fixture.paths.size());
		fixture.advance(60_000);
		fixture.power();
		assertEquals(4, fixture.paths.size());
	}

	private static SharingApiClient.SharingApiException throttle(int status, long delay) {
		return new SharingApiClient.SharingApiException(status,
			status == 429 ? "sharing_rate_limited" : "sharing_limits_unavailable", delay);
	}

	private static SharingHttpTransport.Response offer(int revision) {
		return new SharingHttpTransport.Response(200, """
			{"party_promotion_enabled":true,"party_promotion_active":true,"party_promotion_expires_on":"2030-01-01",
			"patreon_trial_available":false,"credits_enabled":true,"revision":%d}
			""".formatted(revision), Map.of());
	}

	private static final class Fixture {
		final AtomicLong now = new AtomicLong();
		final AtomicReference<String> account = new AtomicReference<>("first");
		final List<String> paths = new ArrayList<>();
		final List<CompletableFuture<SharingHttpTransport.Response>> replies = new ArrayList<>();
		final SharingOfferService service = new SharingOfferService((token, path, method, body) -> {
			paths.add(path);
			var future = new CompletableFuture<SharingHttpTransport.Response>();
			replies.add(future);
			return future;
		}, now::get, account::get);

		void advance(long milliseconds) { now.addAndGet(TimeUnit.MILLISECONDS.toNanos(milliseconds)); }
		CompletableFuture<SharingApiClient.WaypointParty> power() {
			return service.power(account.get(), new SharingWorldContext("server", "world", "dimension", "instance", List.of()),
				"Host", List.of(), null, "party");
		}
	}
}
