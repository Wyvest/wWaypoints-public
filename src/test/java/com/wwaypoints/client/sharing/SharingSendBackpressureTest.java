package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class SharingSendBackpressureTest {
	@TempDir Path temporary;

	@Test void backpressureKeepsFrozenIdentitySnapshotAndConsentAcrossRestart() {
		for (int status : List.of(429, 503)) {
			var journal = new OneTimeSendJournal(temporary.resolve(status + ".json"));
			var attempt = attempt("First");
			attempt.recordAttempt();
			var attempts = new LinkedHashMap<>(java.util.Map.of("first", attempt));
			assertTrue(journal.save(attempts));
			var reply = CompletableFuture.failedFuture(throttle(status));
			var failure = assertThrows(CompletionException.class, reply::join);
			SharingCreditService.completeAttempt(attempts, journal, attempt, false, failure);
			assertSame(attempt, attempts.get("first"));
			var restored = journal.load().get("first");
			assertEquals(attempt.requestId, restored.requestId);
			assertEquals(attempt.body, restored.body);
			assertEquals(4, restored.maximumCost());
			assertTrue(restored.attempted());
			restored.prepareAuthorization(true, () -> { throw new AssertionError("Must retain frozen consent"); }).join();
			assertEquals(4, restored.maximumCost());
		}
	}

	@Test void throttledBatchReportsUnsentRecipientsWithoutContinuingOrFreezingThem() {
		for (int status : List.of(429, 503)) {
			var first = attempt("First");
			first.recordAttempt();
			var second = attempt("Second");
			var third = attempt("Third");
			var plan = new SharingCreditService.Plan(List.of(first, second, third));
			var reported = new ArrayList<String>();
			var nextRequests = new AtomicInteger();
			SharingCreditService.continueBatch(plan, 1, new CompletionException(throttle(status)), (username, result) -> {
				reported.add(username);
				assertFalse(result.successful());
			}, nextRequests::incrementAndGet);
			assertEquals(List.of("Second", "Third"), reported);
			assertEquals(0, nextRequests.get());
			assertFalse(second.attempted());
			assertFalse(third.attempted());
			assertEquals(4, second.maximumCost());
		}
	}

	@Test void definitiveRejectionStillClearsOnlyAnInitialAttempt() {
		var journal = new OneTimeSendJournal(temporary.resolve("rejected.json"));
		var attempt = attempt("First");
		attempt.recordAttempt();
		var attempts = new LinkedHashMap<>(java.util.Map.of("first", attempt));
		assertTrue(journal.save(attempts));
		var denied = new SharingApiClient.SharingApiException(403, "credit_disabled");
		SharingCreditService.completeAttempt(attempts, journal, attempt, true, denied);
		assertSame(attempt, attempts.get("first"));
		SharingCreditService.completeAttempt(attempts, journal, attempt, false, denied);
		assertTrue(attempts.isEmpty());
		assertTrue(journal.load().isEmpty());
	}

	@Test void successfulOrOrdinaryFailedSendContinuesTheRemainingBatch() {
		var plan = new SharingCreditService.Plan(List.of(attempt("First"), attempt("Second")));
		var nextRequests = new AtomicInteger();
		SharingCreditService.continueBatch(plan, 1, null, (username, result) -> fail("Unexpected skipped send"), nextRequests::incrementAndGet);
		SharingCreditService.continueBatch(plan, 1, new IllegalStateException("offline"),
			(username, result) -> fail("Unexpected skipped send"), nextRequests::incrementAndGet);
		assertEquals(2, nextRequests.get());
	}

	private static SharingApiClient.SharingApiException throttle(int status) {
		return new SharingApiClient.SharingApiException(status,
			status == 429 ? "sharing_rate_limited" : "sharing_limits_unavailable", 90_000);
	}

	private static OneTimeSendAttempt attempt(String username) {
		var body = new JsonObject();
		body.addProperty("snapshot", "frozen coordinates");
		var attempt = new OneTimeSendAttempt("account", new SharingWorldContext("server", "world", "dimension", "instance", List.of()), username, body);
		attempt.authorize(new SharingApiClient.CreditQuote(4, 10, true));
		return attempt;
	}
}
