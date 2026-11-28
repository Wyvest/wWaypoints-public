package com.wwaypoints.client.sharing;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** A departure the backend did not hear must be told again: the open socket no longer says it. */
class SharingPresenceWithdrawalTest {
	private static final SharingWorldContext HOME = place("play.example", "home", "i-1");
	private static final SharingWorldContext AWAY = place("other.example", "away", "i-2");
	private final AtomicLong now = new AtomicLong();
	private final List<SharingWorldContext> sent = new ArrayList<>();
	private final List<CompletableFuture<Void>> answers = new ArrayList<>();
	private final SharingPresenceWithdrawal withdrawal = new SharingPresenceWithdrawal((token, context) -> {
		sent.add(context);
		var answer = new CompletableFuture<Void>();
		answers.add(answer);
		return answer;
	}, now::get, () -> 0);

	@Test void aFailedDepartureIsRetriedWithBoundedBackoff() {
		withdrawal.leave("a", HOME);
		List<Long> times = new ArrayList<>(List.of(0L));
		fail(503, 0);
		for (long t = 50; t < 3_600_000; t += 50) {
			now.set(t);
			int before = sent.size();
			withdrawal.tick("a");
			if (sent.size() > before) { times.add(t); fail(503, 0); }
		}
		assertEquals(SharingPresenceWithdrawal.MAX_ATTEMPTS, sent.size());
		assertEquals(2_000, times.get(1));
		for (int i = 2; i < times.size(); i++)
			assertTrue(times.get(i) - times.get(i - 1) >= times.get(i - 1) - times.get(i - 2), times.toString());
	}

	@Test void aDepartureStopsWhenHeardAndWaitsOutRetryAfter() {
		withdrawal.leave("a", HOME);
		fail(429, 25_000);
		now.set(24_999);
		withdrawal.tick("a");
		assertEquals(1, sent.size());
		now.set(25_000);
		withdrawal.tick("a");
		withdrawal.tick("a");
		assertEquals(2, sent.size(), "one attempt at a time");
		answers.get(1).complete(null);
		now.set(9_000_000);
		withdrawal.tick("a");
		assertEquals(2, sent.size());
	}

	@Test void aCancelledRequestIsRetriedBecauseJoiningInvalidatesRequestsInFlight() {
		withdrawal.leave("a", HOME);
		answers.get(0).completeExceptionally(new CancellationException("Sharing context changed"));
		now.set(2_000);
		withdrawal.tick("a");
		assertEquals(2, sent.size());
	}

	@Test void aRefusalThatCannotSucceedIsNotRetried() {
		for (int status : new int[]{400, 401, 403, 404, 426}) {
			sent.clear();
			answers.clear();
			withdrawal.leave("a", HOME);
			fail(status, 0);
			now.addAndGet(600_000);
			withdrawal.tick("a");
			assertEquals(1, sent.size(), "retried " + status);
		}
	}

	@Test void aRejoinDropsTheRetryBeforeItsReportIsSent() {
		withdrawal.leave("a", HOME);
		fail(503, 0);
		withdrawal.report("a", place("play.example", "home", "i-new"), CompletableFuture::new);
		now.set(600_000);
		withdrawal.tick("a");
		assertEquals(1, sent.size(), "the departure ran after a report for the same place");
	}

	@Test void aRejoinReportWaitsForADepartureAlreadyInFlight() {
		withdrawal.leave("a", HOME);
		var reports = new AtomicInteger();
		var result = withdrawal.report("a", HOME, () -> {
			reports.incrementAndGet();
			return CompletableFuture.completedFuture(true);
		});
		assertEquals(0, reports.get(), "the departure could arrive after the report");
		fail(503, 0);
		assertTrue(result.join());
		assertEquals(1, reports.get());
		now.set(600_000);
		withdrawal.tick("a");
		assertEquals(1, sent.size());
	}

	@Test void aMoveEndsTheRetryOnlyOnceItsReportIsAcknowledged() {
		withdrawal.leave("a", HOME);
		fail(503, 0);
		withdrawal.report("a", AWAY, () -> CompletableFuture.failedFuture(new java.io.IOException("lost")));
		now.set(2_000);
		withdrawal.tick("a");
		assertEquals(2, sent.size(), "an unacknowledged report leaves the old place standing");
		fail(503, 0);
		withdrawal.report("a", AWAY, () -> CompletableFuture.completedFuture(true));
		now.set(600_000);
		withdrawal.tick("a");
		assertEquals(2, sent.size());
	}

	@Test void anOldReportsLateAcknowledgementDoesNotCancelTheDeparture() {
		var late = new CompletableFuture<Boolean>();
		withdrawal.report("a", HOME, () -> late);
		withdrawal.leave("a", HOME);
		fail(503, 0);
		late.complete(true);
		now.set(2_000);
		withdrawal.tick("a");
		assertEquals(2, sent.size());
	}

	@Test void aReportHeldForARejoinIsNotSentAfterLeavingAgain() {
		withdrawal.leave("a", HOME);
		var reports = new AtomicInteger();
		var held = withdrawal.report("a", HOME, () -> {
			reports.incrementAndGet();
			return CompletableFuture.completedFuture(true);
		});
		withdrawal.leave("a", HOME);
		answers.get(0).complete(null);
		assertTrue(held.isCompletedExceptionally());
		assertEquals(0, reports.get());
	}

	@Test void leavingAnUnacknowledgedPlaceKeepsTheEarlierDeparture() {
		withdrawal.leave("a", HOME);
		fail(503, 0);
		withdrawal.leave("a", AWAY);
		now.set(2_000);
		withdrawal.tick("a");
		assertEquals(List.of(HOME, AWAY, HOME), sent);
	}

	@Test void fiveQuickHopsThenBackToTheFirstStillWaitsForItsDepartureInFlight() {
		for (int hop = 1; hop <= 5; hop++) withdrawal.leave("a", hop(hop));
		var reports = new AtomicInteger();
		var result = withdrawal.report("a", hop(1), () -> counted(reports));
		assertEquals(0, reports.get(), "the evicted departure could land after this report and erase it");
		answers.get(0).complete(null);
		assertTrue(result.join());
		assertEquals(1, reports.get());
		now.set(600_000);
		withdrawal.tick("a");
		assertEquals(0, sent.stream().skip(5).filter(hop(1)::equals).count());
	}

	@Test void aTokenRefreshStillWaitsForTheOldTokensDepartureInFlight() {
		withdrawal.leave("a", HOME);
		withdrawal.tick("refreshed");
		var reports = new AtomicInteger();
		withdrawal.report("refreshed", HOME, () -> counted(reports));
		assertEquals(0, reports.get(), "the same player's departure could land after this report");
		fail(503, 0);
		assertEquals(1, reports.get());
		now.set(600_000);
		withdrawal.tick("refreshed");
		assertEquals(1, sent.size());
	}

	@Test void aRequestThatNeverCompletesIsGivenUpAndItsLateAnswerIsIgnored() {
		withdrawal.leave("a", HOME);
		now.set(29_999);
		withdrawal.tick("a");
		assertEquals(1, sent.size());
		now.set(30_000);
		withdrawal.tick("a");
		now.set(32_000);
		withdrawal.tick("a");
		assertEquals(2, sent.size());
		answers.get(0).complete(null);
		var reports = new AtomicInteger();
		withdrawal.report("a", HOME, () -> counted(reports));
		assertEquals(0, reports.get(), "the first attempt's late answer settled the second");
		answers.get(1).complete(null);
		assertEquals(1, reports.get());
	}

	@Test void aReportHeldByARequestThatNeverCompletesIsReleased() {
		withdrawal.leave("a", HOME);
		var reports = new AtomicInteger();
		withdrawal.report("a", HOME, () -> counted(reports));
		now.set(29_999);
		withdrawal.tick("a");
		assertEquals(0, reports.get());
		now.set(30_000);
		withdrawal.tick("a");
		assertEquals(1, reports.get());
		now.set(600_000);
		withdrawal.tick("a");
		assertEquals(1, sent.size());
	}

	@Test void requestsThatNeverCompleteCannotAccumulate() {
		for (int hop = 0; hop < 1_000; hop++) withdrawal.leave("a", hop(hop));
		withdrawal.tick("a");
		assertEquals(8, sent.size(), "every request in flight is remembered, so their number is the bound");
		now.set(30_000);
		withdrawal.tick("a");
		assertTrue(sent.size() <= 16);
		assertTrue(sent.contains(hop(999)), "the departure held back by the bound was never sent");
	}

	@Test void anAccountChangeOrSignOutDropsTheRetry() {
		for (String next : List.of("b", "")) {
			sent.clear();
			answers.clear();
			withdrawal.leave("a", HOME);
			fail(503, 0);
			withdrawal.tick(next);
			now.addAndGet(600_000);
			withdrawal.tick(next);
			withdrawal.tick("a");
			assertEquals(1, sent.size());
		}
	}

	@Test void theRealTransportHearsTheDepartureAfterA503AndWaitsItsRetryAfter() throws Exception {
		var calls = new AtomicInteger();
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/sharing/presence/disconnect", exchange -> {
			exchange.getRequestBody().readAllBytes();
			int call = calls.incrementAndGet();
			if (call == 1) exchange.getResponseHeaders().set("Retry-After", "9");
			exchange.sendResponseHeaders(call == 1 ? 503 : 204, -1);
			exchange.close();
		});
		server.start();
		try {
			var clock = new AtomicLong();
			var api = new SharingApiClient(new SharingHttpTransport(
				URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/sharing/"),
				new SharingRetryBackoff(clock::get, () -> 0, () -> 0)));
			var outcome = new AtomicReference<CompletableFuture<Void>>();
			var real = new SharingPresenceWithdrawal((token, context) -> {
				var future = api.disconnectPresence(token, context);
				outcome.set(future);
				return future;
			}, clock::get, () -> 0);
			real.leave("a", HOME);
			assertThrows(RuntimeException.class, () -> outcome.get().join());
			clock.set(8_999);
			real.tick("a");
			assertEquals(1, calls.get());
			clock.set(9_000);
			long deadline = System.nanoTime() + 5_000_000_000L;
			while (calls.get() < 2 && System.nanoTime() < deadline) { real.tick("a"); Thread.sleep(5); }
			assertEquals(2, calls.get());
			outcome.get().join();
		} finally { server.stop(0); }
	}

	@Test void theServiceRoutesDeparturesAndReportsThroughIt() throws Exception {
		String service = Files.readString(Path.of("src/client/java/com/wwaypoints/client/sharing/WaypointSharingService.java"));
		for (String wiring : List.of("withdrawal.leave(token, disconnectContext)", "withdrawal.report(token, context,",
			"withdrawal.tick(auth.sessionToken())", "if (stream.block()) onWorldDisconnect();", "stream.unblock()"))
			assertTrue(service.contains(wiring), wiring);
		assertFalse(service.contains("api.disconnectPresence(token, disconnectContext)"));
	}

	@Test void aForbiddingServerDoesNotCancelEveryRequestOnEveryTick() throws Exception {
		String enforcement = Files.readString(Path.of("src/client/java/com/wwaypoints/client/ServerPolicyEnforcement.java"));
		assertFalse(enforcement.contains(".onWorldDisconnect()"));
		assertTrue(enforcement.contains(".onServerPolicyBlocked()"));
	}

	private static SharingWorldContext hop(int n) { return place("hop" + n + ".example", "w" + n, "hop-" + n); }

	private static CompletableFuture<Boolean> counted(AtomicInteger reports) {
		reports.incrementAndGet();
		return CompletableFuture.completedFuture(true);
	}

	private void fail(int status, long retryAfter) {
		answers.get(answers.size() - 1).completeExceptionally(new CompletionException(
			new SharingApiClient.SharingApiException(status, "refused", retryAfter)));
	}

	private static SharingWorldContext place(String server, String world, String instance) {
		return new SharingWorldContext(server, world, "overworld", instance, List.of("Player"));
	}
}
