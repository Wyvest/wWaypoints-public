package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/** A backend that cannot withdraw a player by request must still see the socket close when they leave. */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class SharingWorldPresenceTest {
	private static final String OLD = "{\"type\":\"ready\",\"rev\":1,\"party\":1,\"folders\":1,\"client\":1,\"features\":[\"presence\",\"roster\"],"
		+ "\"roster\":{\"rev\":1,\"players\":[{\"u\":7,\"n\":\"Neighbour\"}]},"
		+ "\"pace\":{\"presence_ms\":15000,\"read_ms\":8000,\"reconnect_ms\":7000}}";
	private static final String NEW = OLD.replace("\"presence\",\"roster\"", "\"presence\",\"roster\",\"disconnect_withdraws\"");
	private static final String BARE = "{\"type\":\"ready\"}";
	private static final SharingWorldContext HOME = place("home", "overworld", "i-1");

	private long now;
	private long jitter;
	private String token = "a";
	private String account = "uuid-a";
	private boolean gate = true;
	private boolean policy = true;
	/** The connection's own gate, which a retired release or a closed launch gate shuts. */
	private boolean liveGate = true;
	private Supplier<CompletableFuture<Boolean>> restReply = () -> CompletableFuture.completedFuture(true);
	private final List<String> notices = new ArrayList<>();
	private final List<Attempt> attempts = new ArrayList<>();
	private final List<SharingWorldContext> departures = new java.util.concurrent.CopyOnWriteArrayList<>();
	private final List<CompletableFuture<Void>> departed = new java.util.concurrent.CopyOnWriteArrayList<>();
	private final List<SharingWorldContext> rest = new ArrayList<>();
	private final SharingLiveConnection live = new SharingLiveConnection((t, listener) -> {
		Attempt attempt = new Attempt(listener, new CompletableFuture<>());
		attempts.add(attempt);
		return attempt.future;
	}, () -> now, () -> jitter, () -> liveGate);
	private final SharingAccountStream stream = new SharingAccountStream(null, live);
	private final SharingPresenceWithdrawal withdrawal = new SharingPresenceWithdrawal((t, context) -> {
		departures.add(context);
		departed.add(new CompletableFuture<>());
		return departed.get(departed.size() - 1);
	}, () -> now, () -> 0);
	private final SharingWorldPresence presence = new SharingWorldPresence(stream, withdrawal, (t, context) -> {
		rest.add(context);
		return restReply.get();
	}, () -> token, () -> account, () -> gate, () -> policy);

	@BeforeEach void listen() {
		SharingLiveConnection.noticeSink(new SharingLiveConnection.NoticeSink() {
			public void connected(boolean recovered) { notices.add("connected"); }
			public void dropped() { notices.add("dropped"); }
			public void exhausted() { notices.add("exhausted"); }
		});
	}

	@AfterEach void restore() {
		SharingLiveConnection.noticeSink(null);
		SharingStreamPace.reset();
		SharingHttpPace.reset();
	}

	@Test void leavingClosesTheSocketWhenTheBackendCannotWithdraw() {
		Socket socket = connect(OLD);
		presence.left(HOME);
		assertTrue(socket.aborted, "the old backend keeps listing a player whose socket stays open");
		assertEquals(List.of(HOME), departures, "the departure is still told");
		assertFalse(live.connected());
	}

	@Test void leavingKeepsTheSocketWhenTheCurrentConnectionAdvertisesWithdrawal() {
		Socket socket = connect(NEW);
		presence.left(HOME);
		presence.joined(null);
		run(60_000);
		assertFalse(socket.aborted);
		assertEquals(1, attempts.size());
	}

	@Test void anAdvertisementBelongsToItsConnectionOnly() {
		Socket first = connect(NEW);
		first.listener.onClose(first, 1006, "");
		run(60_000);
		Socket second = open(OLD);
		presence.left(HOME);
		assertTrue(second.aborted, "a rolled-back backend inherited the previous connection's promise");
	}

	@Test void leavingBeforeReadyClosesAnOpenSocket() {
		live.tick(token);
		Socket socket = open(null);
		presence.left(HOME);
		assertTrue(socket.aborted);
		socket.text(NEW);
		assertFalse(live.connected());
	}

	@Test void leavingBeforeTheReconnectIsReadyDoesNotTrustThePreviousPromise() {
		Socket first = connect(NEW);
		first.listener.onClose(first, 1006, "");
		run(60_000);
		Socket second = open(null);
		presence.left(HOME);
		assertTrue(second.aborted);
	}

	@Test void leavingDuringTheHandshakeSupersedesItAndStaysSingleFlight() {
		live.tick(token);
		presence.left(HOME);
		run(9_950);
		assertEquals(1, attempts.size());
		Socket late = open(null);
		assertTrue(late.aborted);
		run(1_000);
		assertEquals(2, attempts.size());
	}

	@Test void aJoinThatNoDisconnectCameBeforeIsALeaveToo() {
		Socket socket = connect(OLD);
		presence.joined(HOME);
		assertTrue(socket.aborted);
	}

	@Test void joiningAfterAnOrdinaryLeaveDoesNotCloseTheNewSocket() {
		connect(OLD);
		presence.left(HOME);
		run(60_000);
		Socket socket = open(OLD);
		presence.joined(null);
		assertFalse(socket.aborted);
		assertEquals(2, attempts.size());
	}

	@Test void aRejoinRightAfterPublishesOverHttpUntilTheSocketIsBack() {
		connect(OLD);
		presence.left(HOME);
		departed.get(0).complete(null);
		presence.joined(null);
		SharingWorldContext next = place("home", "overworld", "i-2");
		assertTrue(presence.report(token, next).join());
		assertEquals(List.of(next), rest, "presence must not wait for the reconnect");
		run(60_000);
		Socket socket = open(OLD);
		presence.report(token, next);
		assertEquals(1, rest.size());
		assertEquals(1, socket.sent.stream().filter(frame -> frame.contains("\"presence\"")).count());
	}

	@Test void dimensionChangesAndInvalidContextsNeverCloseIt() {
		Socket socket = connect(OLD);
		for (int i = 0; i < 2_000; i++) {
			// An invalid context only ticks; a dimension change only reports, and is answered.
			if (i % 2 == 0) assertTrue(presence.admitWorld(Assertions::unexpected));
			else acknowledge(socket, place("home", "dim" + i, "i-" + i));
			now += 50;
			socket.listener.onPing(socket, ByteBuffer.allocate(0));
			live.tick(token);
		}
		assertFalse(socket.aborted);
		assertEquals(1, attempts.size());
		assertTrue(rest.isEmpty());
	}

	@Test void presenceInFlightFailsAtTheCloseAndDoesNotCancelTheDeparture() {
		connect(OLD);
		var report = presence.report(token, HOME);
		presence.left(HOME);
		assertThrows(ExecutionException.class, () -> report.get(5, TimeUnit.SECONDS));
		awaitDepartures(1);
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		now += 2_000;
		withdrawal.tick(token, account, false);
		assertEquals(List.of(HOME, HOME), departures);
	}

	@Test void theOldRosterIsGoneAfterTheCloseAndHiddenWhenTheSocketStays() {
		connect(OLD);
		assertTrue(live.rosterPlayers(token).isPresent());
		presence.left(HOME);
		assertTrue(live.rosterPlayers(token).isEmpty());
		run(60_000);
		open(NEW);
		assertTrue(live.rosterPlayers(token).isPresent());
		presence.left(HOME);
		assertTrue(live.rosterPlayers(token).isEmpty());
	}

	@Test void aChangeNobodyReadSurvivesTheClose() {
		Socket socket = connect(OLD);
		live.takeRefresh();
		socket.text("{\"type\":\"changed\",\"kind\":\"folders\",\"rev\":2}");
		presence.left(HOME);
		assertEquals(0, live.takeRefresh());
		run(60_000);
		open(OLD.replace("\"folders\":1", "\"folders\":2"));
		assertTrue((live.takeRefresh() & SharingLiveConnection.FOLDERS) != 0);
	}

	@Test void anIntentionalCloseSaysNothingAndNeitherDoesItsReconnect() {
		for (int i = 0; i < 30; i++) {
			connect(OLD);
			presence.left(HOME);
			now += 60_000;
		}
		assertEquals(List.of(), notices);
		assertEquals(30, attempts.size(), "intentional closes must not spend the attempt budget");
	}

	@Test void failuresAndBackoffSurviveTheClose() {
		for (int drop = 0; drop < 4; drop++) {
			Socket socket = connect(BARE);
			socket.listener.onClose(socket, 1006, "");
		}
		connect(BARE);
		presence.left(HOME);
		Socket socket = connect(BARE);
		socket.listener.onClose(socket, 1006, "");
		long dropped = now;
		awaitAttempt();
		assertEquals(80_000, now - dropped, "four quick drops had doubled the 5 s wait four times");
	}

	/** Leaving on every tick, whatever stage the connection has reached: six handshakes a minute. */
	@Test void leavingOnEveryTickIsBoundedToSixHandshakesAMinute() {
		for (int run = 0; run < 18; run++) {
			int stage = run % 3;
			jitter = run < 9 ? 0 : 999;
			String ready = ready(run / 3 % 3);
			attempts.clear();
			live.tick("");
			now += 600_000;
			List<Long> times = new ArrayList<>();
			for (long end = now + 600_000; now < end; now += 50) {
				int before = attempts.size();
				live.tick(token);
				if (attempts.size() > before) times.add(now);
				Attempt last = attempts.get(attempts.size() - 1);
				if (stage == 0 && !last.opened) open(ready);
				if (stage == 1 && !last.opened) open(null);
				presence.left(HOME);
				presence.joined(null);
				if (stage == 2 && !last.opened) open(null);
			}
			assertTrue(times.size() > 25, "stopped reconnecting: " + times);
			for (long from : times) {
				long minute = times.stream().filter(t -> t >= from && t < from + 60_000).count();
				assertTrue(minute <= 6, "stage " + stage + ": " + minute + " handshakes in a minute");
			}
		}
	}

	@Test void movingEveryFifteenSecondsForAnHourIsBackWithinSixSecondsEachTime() {
		for (int run = 0; run < 6; run++) {
			jitter = run < 3 ? 0 : 999;
			now += 600_000;
			connect(ready(run % 3));
			List<Long> times = new ArrayList<>(List.of(now));
			for (int hop = 0; hop < 200; hop++) {
				now += 15_000;
				long left = now;
				presence.left(HOME);
				presence.joined(null);
				awaitAttempt();
				open(ready(run % 3));
				times.add(now);
				assertTrue(now - left <= 6_000, "level " + run % 3 + " waited " + (now - left));
			}
			assertBounded(times);
		}
	}

	/** Fifteen seconds is the most an intentional close costs while six handshakes a minute are not spent. */
	@Test void repeatedLeavesWaitAtMostFifteenSecondsAfterJitterAtEveryLevel() {
		for (int run = 0; run < 6; run++) {
			jitter = run < 3 ? 0 : 999;
			now += 600_000;
			List<Long> times = new ArrayList<>();
			connect(ready(run % 3));
			times.add(now);
			// Every leave is measured, after staying for anything from no time to eleven seconds.
			for (int hop = 0; hop < 240; hop++) {
				now += hop < 120 ? 0 : (hop % 12) * 1_000L;
				live.tick(token);
				long left = now;
				presence.left(HOME);
				presence.joined(null);
				awaitAttempt();
				open(ready(run % 3));
				times.add(now);
				assertTrue(now - left <= 15_000, "level " + run % 3 + " hop " + hop + " waited " + (now - left));
			}
			assertBounded(times);
		}
	}

	@Test void theSpacingOfRepeatedLeavesIsSpreadToo() {
		jitter = 999;
		connect(BARE);
		presence.left(HOME);
		connect(BARE);
		long left = now;
		presence.left(HOME);
		awaitAttempt();
		assertTrue(now - left > 14_900, "waited " + (now - left));
	}

	/** Nothing spaces account changes, so only the limit itself holds here. */
	@Test void evenSessionsThatChangeOnEveryTickAreBoundedToSixHandshakesAMinute() {
		List<Long> times = new ArrayList<>();
		for (int i = 0; i < 12_000; i++, now += 50) {
			int before = attempts.size();
			live.tick(i % 2 == 0 ? "a" : "b");
			if (attempts.size() > before) { times.add(now); open(BARE); }
		}
		assertBounded(times);
		assertTrue(times.size() >= 55, "the limit must not cost more than it has to: " + times.size());
	}

	@Test void leavingASocketThatNeverBecameReadyDoesNotSkipTheOutagesBackoff() {
		for (int drop = 0; drop < 4; drop++) {
			Socket socket = connect(BARE);
			socket.listener.onClose(socket, 1006, "");
		}
		connect(null);
		long left = now;
		presence.left(HOME);
		awaitAttempt();
		assertTrue(now - left >= 80_000, "waited only " + (now - left));
	}

	@Test void aHungHandshakesLateFailureDoesNotCountAgainstItsSuccessor() {
		live.tick(token);
		Attempt hung = attempts.get(0);
		presence.left(HOME);
		awaitAttempt();
		hung.future.completeExceptionally(new java.io.IOException("offline"));
		Socket socket = open(BARE);
		assertTrue(live.connected());
		socket.listener.onClose(socket, 1006, "");
		long dropped = now;
		awaitAttempt();
		assertEquals(5_000, now - dropped);
	}

	@Test void noMixOfLeavesDropsFlickerAndRejoinsExceedsSixHandshakesAMinute() {
		for (int seed = 0; seed < 60; seed++) {
			var random = new java.util.Random(seed);
			now += 600_000;
			List<Long> times = new ArrayList<>();
			for (long end = now + 900_000; now < end; now += 50) {
				jitter = random.nextInt(1_000);
				int before = attempts.size();
				live.tick(token);
				if (attempts.size() > before) times.add(now);
				Attempt last = attempts.get(attempts.size() - 1);
				int roll = random.nextInt(40);
				if (!last.opened && roll < 20) open(roll < 2 ? null : ready(random.nextInt(3)));
				else if (!last.opened && roll == 20) { last.opened = true; last.future.completeExceptionally(new java.io.IOException("refused")); }
				if (roll < 10 + seed % 20) presence.left(HOME);
				if (roll % 7 == 0) presence.joined(roll % 2 == 0 ? HOME : null);
				if (roll == 39 && last.socket != null) last.socket.listener.onClose(last.socket, 1006, "");
				if (roll % 5 == 0) presence.admitWorld(Assertions::unexpected);
			}
			assertBounded(times);
		}
	}

	@Test void aLeaveDuringBackoffChangesNothing() {
		for (int level = 0; level < 3; level++) {
			Socket socket = connect(ready(level));
			socket.listener.onClose(socket, 1006, "");
			long dropped = now;
			long expected = 0;
			now += 1_000;
			presence.left(HOME);
			presence.joined(null);
			awaitAttempt();
			expected = now - dropped;
			assertTrue(expected >= new long[]{5_000, 20_000, 60_000}[level], "level " + level + " waited only " + expected);
			now += 600_000;
			open(BARE);
			now += 600_000;
			live.tick("");
		}
	}

	@Test void aLeaveNeverShortensAServedRetryAfter() {
		live.tick(token);
		refuse(429, "40");
		long refused = now;
		now += 100;
		presence.left(HOME);
		awaitAttempt();
		assertTrue(now - refused >= 40_000);
		Socket socket = open(BARE);
		socket.text("{\"type\":\"retry\",\"after_ms\":45000}");
		long asked = now;
		presence.left(HOME);
		awaitAttempt();
		assertTrue(now - asked >= 45_000);
	}

	@Test void aRetirementOfTheHandshakeALeaveSupersededIsStillHonoured() {
		live.onRetired(() -> { });
		live.tick(token);
		presence.left(HOME);
		refuse(426, "");
		for (int i = 0; i < 1_000; i++) { now += 1_000; live.tick(token); }
		assertEquals(1, attempts.size());
	}

	@Test void aRefusalOfAnotherAccountsHandshakeIsIgnored() {
		live.tick("a");
		live.tick("b");
		refuse(429, "40");
		live.tick("b");
		assertEquals(2, attempts.size());
	}

	@Test void aRealOutageAfterALeaveStillBacksOffWhetherOrNotThePlayerKeepsLeaving() {
		for (boolean leaving : new boolean[]{false, true}) {
			live.tick("");
			now += 600_000;
			connect(BARE);
			now += 120_000;
			presence.left(HOME);
			List<Long> gaps = new ArrayList<>();
			long previous = 0;
			for (int i = 0; i < 6; i++) {
				awaitAttempt();
				if (previous != 0) gaps.add(now - previous);
				previous = now;
				if (leaving) presence.left(HOME);
				refuse(0, "");
			}
			assertTrue(gaps.get(4) >= 80_000, "leaving " + leaving + ": " + gaps);
			for (int i = 1; i < gaps.size(); i++) assertTrue(gaps.get(i) >= gaps.get(i - 1), gaps.toString());
		}
	}

	/**
	 * The backend's row for this player, as a one-time send reads it: present only while a
	 * report stands that no later disconnect for the same instance removed.
	 */
	@Test void aMoverStaysReachableThroughAHopInTheSameWorld() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		presence.joined(HOME);
		SharingWorldContext next = place("home", "overworld", "i-2");
		socket.sent.clear();
		now += 50;
		presence.admitAnywhere(Assertions::unexpected);
		var report = presence.report(token, next);
		assertTrue(departures.isEmpty(), "the row a sender looks up is deleted before the next one exists");
		assertEquals(1, socket.sent.size(), "the next place's report waits for a departure");
		socket.text("{\"type\":\"presence_ack\",\"seq\":2,\"roster_rev\":1}");
		assertFalse(report.isCompletedExceptionally());
		for (int i = 0; i < 200; i++) { awaitSettled(report); now += 50; presence.admitAnywhere(Assertions::unexpected); }
		assertTrue(departures.isEmpty(), "the report replaced the old place, so there is nothing left to withdraw");
	}

	@Test void aMoverWhoseNextReportFailsIsStillWithdrawn() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		presence.joined(HOME);
		var lost = withdrawal.report(token, place("lobby", "overworld", "i-2"), () -> CompletableFuture.failedFuture(new java.io.IOException("lost")));
		assertTrue(lost.isCompletedExceptionally());
		now += 2_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertTrue(departures.contains(HOME));
	}

	@Test void aRealLeaveIsToldAtOnceEvenRightAfterAHop() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		SharingWorldContext next = place("lobby", "overworld", "i-2");
		presence.joined(HOME);
		presence.left(next);
		assertTrue(departures.contains(next), "only a join waits");
		now += 2_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertTrue(departures.contains(HOME));
	}

	@Test void unacknowledgedPlacesAreBoundedAndNeverPushOutTheOneTheBackendHolds() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		for (int i = 0; i < 1_000; i++)
			withdrawal.report(token, place("w" + i, "overworld", "x-" + i), () -> CompletableFuture.failedFuture(new java.io.IOException("lost")));
		presence.left(place("last", "overworld", "x-last"));
		assertTrue(departures.contains(HOME), "the acknowledged place was evicted: " + departures);
		assertEquals(4, departures.size());
	}

	@Test void aReportThatThrowsOrReturnsNothingIsNotLeftInFlight() {
		for (Supplier<CompletableFuture<Boolean>> broken : List.<Supplier<CompletableFuture<Boolean>>>of(
			() -> { throw new IllegalArgumentException("broken"); }, () -> { throw new IllegalStateException("broken"); },
			() -> { throw new NoClassDefFoundError("broken"); }, () -> null)) {
			int before = departures.size();
			try {
				assertTrue(withdrawal.report(token, HOME, broken).isCompletedExceptionally());
			} catch (Throwable escaped) { fail("escaped: " + escaped); }
			withdrawal.leave(token, account, HOME);
			assertEquals(before + 1, departures.size(), "the departure waits for a report that will never end");
			departed.get(before).complete(null);
		}
	}

	@Test void aDepartureThatThrowsOrReturnsNothingIsRetried() {
		for (int kind = 0; kind < 3; kind++) {
			int broken = kind;
			AtomicInteger calls = new AtomicInteger();
			var failing = new SharingPresenceWithdrawal((t, context) -> {
				if (calls.incrementAndGet() > 1) return CompletableFuture.completedFuture(null);
				if (broken == 0) throw new IllegalArgumentException("broken");
				if (broken == 1) throw new NoClassDefFoundError("broken");
				return null;
			}, () -> now, () -> 0);
			try { failing.leave(token, account, HOME); } catch (Throwable escaped) { fail("escaped: " + escaped); }
			now += 2_000;
			failing.tick(token, account, false);
			assertEquals(2, calls.get());
		}
	}

	@Test void aTokenChangeAlwaysClosesTheOldSocket() {
		for (String next : List.of("refreshed", "")) {
			live.tick("a");
			Socket socket = open(NEW);
			live.tick(next);
			assertTrue(socket.aborted);
			live.tick("");
		}
	}

	@Test void aTokenRefreshKeepsThePlayersUnheardDeparture() {
		connect(NEW);
		presence.left(HOME);
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		// The old session ends; nobody is signed in while a new one is proven.
		token = "";
		account = "";
		now += 60_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(1, departures.size(), "sent without a session");
		token = "refreshed";
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(1, departures.size(), "sent before the new session's player was known");
		account = "uuid-a";
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(List.of(HOME, HOME), departures, "the refreshed socket keeps the unheard place alive");
	}

	@Test void aDepartureRefusedForAnExpiredSessionWaitsForTheNextOne() {
		connect(NEW);
		presence.left(HOME);
		departed.get(0).completeExceptionally(new SharingApiClient.SharingApiException(401, "unauthorized", 0));
		now += 600_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(1, departures.size(), "the expired session cannot succeed");
		token = "refreshed";
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(2, departures.size());
	}

	@Test void anotherPlayersSessionNeverSendsIt() {
		connect(NEW);
		presence.left(HOME);
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		token = "b";
		account = "uuid-b";
		now += 600_000;
		presence.admitAnywhere(Assertions::unexpected);
		token = "a";
		account = "uuid-a";
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(1, departures.size());
	}

	@Test void theTickThatRunsEverywhereDrivesTheRetryUnlessTheGateIsClosed() {
		connect(NEW);
		presence.left(HOME);
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		now += 2_000;
		gate = false;
		assertFalse(presence.admitAnywhere(Assertions::unexpected));
		assertEquals(1, departures.size());
		gate = true;
		assertTrue(presence.admitAnywhere(Assertions::unexpected));
		assertEquals(2, departures.size());
	}

	@Test void reportsGoThroughTheDepartureOrdering() {
		connect(NEW);
		presence.left(HOME);
		presence.report(token, HOME);
		assertTrue(rest.isEmpty() && attempts.get(0).socket.sent.isEmpty(), "reported while the departure was in flight");
		departed.get(0).complete(null);
		assertEquals(1, attempts.get(0).socket.sent.size());
	}

	@Test void aForbiddingServerLeavesOnceAndAnAllowingOneResumes() {
		Socket socket = connect(NEW);
		AtomicInteger leaves = new AtomicInteger();
		policy = false;
		for (int i = 0; i < 100; i++) {
			assertFalse(presence.admitAnywhere(leaves::incrementAndGet));
			assertFalse(presence.admitWorld(leaves::incrementAndGet));
		}
		assertEquals(1, leaves.get());
		assertTrue(socket.aborted);
		policy = true;
		assertTrue(presence.admitWorld(Assertions::unexpected));
		run(60_000);
		assertEquals(2, attempts.size());
		policy = false;
		assertFalse(presence.admitAnywhere(leaves::incrementAndGet));
		assertEquals(2, leaves.get(), "the second forbidding server was not left");
	}

	@Test void nothingIsWithdrawnWithoutASessionOrAPlace() {
		presence.left(null);
		presence.left(new SharingWorldContext("s", "", "d", "i", List.of()));
		token = "";
		presence.left(HOME);
		assertTrue(departures.isEmpty());
	}

	@Test void aHopWithNoDisconnectIntoAPlaceWithNoContextWithdrawsThePlaceStillHeld() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(HOME);
		assertEquals(List.of(HOME), departures, "the player stays listed where they no longer are");
		assertFalse(socket.aborted);
		// The next place never resolves: only ticks follow.
		departed.get(0).complete(null);
		for (int i = 0; i < 1_200; i++) { now += 50; presence.admitAnywhere(Assertions::unexpected); presence.admitWorld(Assertions::unexpected); }
		assertEquals(1, departures.size());
		assertTrue(rest.isEmpty());
	}

	@Test void aHopWhoseDepartureIsLostIsRetriedInsideThePlaceWithNoContext() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(HOME);
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		now += 2_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(List.of(HOME, HOME), departures);
	}

	@Test void aJoinAfterTheDisconnectEventDoesNotDepartAgain() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		presence.left(HOME);
		presence.joined(null);
		assertEquals(List.of(HOME), departures);
	}

	@Test void aFirstJoinDepartsNothing() {
		connect(NEW);
		presence.joined(null);
		assertTrue(departures.isEmpty());
	}

	@Test void aFlickeringContextNeverDeparts() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		for (int i = 0; i < 500; i++) {
			now += 50;
			presence.admitAnywhere(Assertions::unexpected);
			presence.admitWorld(Assertions::unexpected);
		}
		assertTrue(departures.isEmpty());
	}

	@Test void aHopIntoAnotherPlaceReportsItOnlyAfterTheDepartureSettled() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(HOME);
		socket.sent.clear();
		SharingWorldContext next = place("lobby", "overworld", "i-2");
		var report = presence.report(token, next);
		assertTrue(socket.sent.isEmpty(), "main's backend drops any buffered report of a player who disconnects");
		departed.get(0).complete(null);
		assertEquals(1, socket.sent.size());
		assertFalse(report.isDone());
		socket.text("{\"type\":\"presence_ack\",\"seq\":2,\"roster_rev\":1}");
		now += 600_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(List.of(HOME), departures);
	}

	@Test void anotherPlacesReportIsNotHeldLongByASlowDeparture() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(HOME);
		socket.sent.clear();
		presence.report(token, place("lobby", "overworld", "i-2"));
		now += 2_999;
		presence.admitAnywhere(Assertions::unexpected);
		assertTrue(socket.sent.isEmpty());
		now += 1;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(1, socket.sent.size());
	}

	@Test void aDuplicateJoinInTheSamePlaceReportsItAgainAfterItsDeparture() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(HOME);
		socket.sent.clear();
		presence.report(token, HOME);
		now += 10_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertTrue(socket.sent.isEmpty(), "the same place must wait however slow its departure is");
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		assertEquals(1, socket.sent.size());
		now += 600_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(1, departures.size());
	}

	@Test void hoppingBackEndsTheRetryBeforeTheOldPlaceIsReported() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(HOME);
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		presence.joined(null);
		presence.report(token, place("home", "overworld", "i-3"));
		now += 20_000;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(1, departures.size());
	}

	@Test void aDepartureWaitsForTheReportInFlightThatCouldUndoIt() {
		Socket socket = connect(NEW);
		presence.report(token, HOME);
		hop(HOME);
		assertTrue(departures.isEmpty(), "the report could arrive after the departure and list the player again");
		socket.text("{\"type\":\"presence_ack\",\"seq\":1,\"roster_rev\":1}");
		awaitDepartures(1);
	}

	@Test void aRetryOnlyWaitsBrieflyForAnUnansweredReportOnAWithdrawalCapableConnection() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(HOME);
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		presence.report(token, place("lobby", "overworld", "i-2"));
		now += 2_999;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(1, departures.size());
		now++;
		presence.admitAnywhere(Assertions::unexpected);
		assertEquals(List.of(HOME, HOME), departures);
	}

	@Test void aReportThatIsNeverAnsweredDelaysADepartureForABoundedTime() {
		connect(BARE);
		withdrawal.report(token, HOME, CompletableFuture::new);
		withdrawal.leave(token, account, HOME);
		now += 29_999;
		withdrawal.tick(token, account, false);
		assertTrue(departures.isEmpty());
		now += 1;
		withdrawal.tick(token, account, false);
		assertEquals(List.of(HOME), departures);
	}

	@Test void anUnacknowledgedMoveStillWithdrawsThePlaceTheBackendHolds() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		SharingWorldContext nether = place("home", "nether", "i-2");
		var lost = withdrawal.report(token, nether, () -> CompletableFuture.failedFuture(new java.io.IOException("lost")));
		assertTrue(lost.isCompletedExceptionally());
		hop(nether);
		assertEquals(java.util.Set.of(HOME, nether), java.util.Set.copyOf(departures));
	}

	@Test void anUnsentReportStillWithdrawsThePlaceTheBackendHolds() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(place("home", "nether", "i-2"));
		assertTrue(departures.contains(HOME), "the backend ignores a departure from an instance it never heard of");
	}

	@Test void anAcknowledgedMoveWithdrawsOnlyTheNewPlace() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		SharingWorldContext nether = place("home", "nether", "i-2");
		acknowledge(socket, nether);
		hop(nether);
		assertEquals(List.of(nether), departures);
	}

	@Test void aPlaceReportedButNoLongerSelectedIsStillWithdrawnOnAJoin() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		hop(null);
		assertEquals(List.of(HOME), departures);
	}

	@Test void anotherPlayersHeldPlaceDoesNotCloseThisPlayersSocket() {
		Socket socket = connect(OLD);
		acknowledge(socket, HOME);
		token = "b";
		account = "uuid-b";
		live.tick(token);
		Socket theirs = open(OLD);
		presence.joined(null);
		assertFalse(theirs.aborted);
		hop(place("away", "overworld", "i-9"));
		assertEquals(1, departures.size(), "the previous player's place left with this session");
		assertEquals("away", departures.get(0).worldKey());
	}

	@Test void anotherPlayersHeldPlaceIsNeverWithdrawnWithThisSession() {
		Socket socket = connect(NEW);
		acknowledge(socket, HOME);
		token = "b";
		account = "uuid-b";
		presence.joined(null);
		assertTrue(departures.isEmpty());
	}

	@Test void aClosedGateSuspendsTheSocketOnBothTicksAndKeepsBackoffAndPace() {
		for (boolean world : new boolean[]{true, false}) {
			gate = true;
			Socket socket = connect(NEW);
			int before = attempts.size();
			gate = false;
			for (int i = 0; i < 100; i++) {
				now += 50;
				assertFalse(world ? presence.admitWorld(Assertions::unexpected) : presence.admitAnywhere(Assertions::unexpected));
			}
			assertTrue(socket.aborted, "a closed gate left the socket open");
			assertFalse(live.connected());
			assertEquals(before, attempts.size());
			assertEquals(7_000, live.pace().reconnectMillis());
			gate = true;
			live.tick(token);
			assertEquals(before, attempts.size(), "reconnected without waiting");
			now += 600_000;
		}
		assertEquals(List.of(), notices);
	}

	@Test void aConnectionThatNeverAdvertisedWithdrawalKeepsTheLegacyOrdering() {
		connect(BARE);
		assertLegacyOrdering();
	}

	@Test void aDroppedConnectionNoLongerVouchesForWithdrawal() {
		Socket socket = connect(NEW);
		socket.listener.onClose(socket, 1006, "");
		assertLegacyOrdering();
	}

	@Test void anotherSessionsConnectionDoesNotVouchForWithdrawal() {
		connect(NEW);
		token = "a2"; // a refresh of the same player's session: its departures carry on
		assertLegacyOrdering();
	}

	@Test void aConnectionWhoseOwnGateClosedDoesNotVouchForWithdrawal() {
		connect(NEW);
		liveGate = false;
		assertLegacyOrdering();
	}

	@Test void aReadyConnectionThatAdvertisesWithdrawalOnlyWaitsBriefly() {
		connect(NEW);
		var older = new CompletableFuture<Boolean>();
		restReply = () -> older;
		withdrawal.report(token, place("lobby", "overworld", "i-2"), restReply);
		now += 3_000;
		presence.left(HOME);
		presence.admitAnywhere(Assertions::unexpected);
		awaitDepartures(1);
		assertEquals(List.of(HOME), departures, "the control: withdrawal capable, so only the place reported waits");
	}

	/**
	 * Without a ready connection of this session that advertises withdrawal, a departure from
	 * one place waits for every report in flight for another, however old: an older backend
	 * can discard that report along with the place left. Leaving, ticking and an answer to
	 * one of two reports must each keep it waiting; the answer to the last releases it.
	 */
	private void assertLegacyOrdering() {
		var older = new CompletableFuture<Boolean>();
		var newer = new CompletableFuture<Boolean>();
		SharingWorldContext lobby = place("lobby", "overworld", "i-2");
		SharingWorldContext arena = place("arena", "overworld", "i-3");
		withdrawal.report(token, lobby, () -> older);
		now += 3_000; // past the grace a withdrawal-capable connection gives
		withdrawal.report(token, arena, () -> newer);
		now += 3_000;
		presence.left(HOME);
		assertEquals(List.of(), departures, "leaving sent a departure past a report in flight");
		assertTrue(presence.admitAnywhere(Assertions::unexpected));
		assertEquals(List.of(), departures, "the tick treated the connection as withdrawal capable");
		newer.complete(true);
		assertTrue(presence.admitAnywhere(Assertions::unexpected));
		assertEquals(List.of(), departures, "one answer released the departure while another report was in flight");
		older.complete(true);
		awaitDepartures(3);
		assertEquals(java.util.Set.of(HOME, lobby, arena), java.util.Set.copyOf(departures));
	}

	private void acknowledge(Socket socket, SharingWorldContext place) {
		var report = presence.report(token, place);
		int seq = com.google.gson.JsonParser.parseString(socket.sent.get(socket.sent.size() - 1)).getAsJsonObject().get("seq").getAsInt();
		socket.text("{\"type\":\"presence_ack\",\"seq\":" + seq + ",\"roster_rev\":1}");
		try {
			assertTrue(report.get(5, TimeUnit.SECONDS));
		} catch (Exception error) { throw new AssertionError(error); }
	}

	/** Source text only: the service itself needs a running game. */
	@Test void theServiceDelegatesToThisSeam() throws Exception {
		String service = Files.readString(Path.of("src/client/java/com/wwaypoints/client/sharing/WaypointSharingService.java"));
		for (String wiring : List.of("worldPresence.joined(lastContext)", "worldPresence.left(disconnectContext)",
			"new SharingPresenceCache(worldPresence::report", "worldPresence.admitWorld(this::onWorldDisconnect)",
			"worldPresence.admitAnywhere(this::onWorldDisconnect)"))
			assertTrue(service.contains(wiring), wiring);
		for (String bypass : List.of("api.disconnectPresence(token", "stream.leaveWorld", "stream.suspend", "stream.presence("))
			assertFalse(service.contains(bypass), bypass);
	}

	/** A join with no disconnect into a place that reports nothing for longer than a join waits. */
	private void hop(SharingWorldContext held) {
		presence.joined(held);
		now += 2_000;
		presence.admitAnywhere(Assertions::unexpected);
	}

	private static String ready(int level) {
		return OLD.replace("7000", List.of("5000", "20000", "60000").get(level));
	}

	private static void assertBounded(List<Long> times) {
		for (long from : times) {
			long minute = times.stream().filter(t -> t >= from && t < from + 60_000).count();
			assertTrue(minute <= 6, minute + " handshakes in a minute from " + from + ": " + times);
		}
	}

	private static void awaitSettled(CompletableFuture<?> future) {
		try {
			future.get(5, TimeUnit.SECONDS);
		} catch (Exception error) { throw new AssertionError(error); }
	}

	private void refuse(int status, String retryAfter) {
		Attempt attempt = attempts.get(attempts.size() - 1);
		attempt.opened = true;
		attempt.future.completeExceptionally(status == 0 ? new java.io.IOException("offline")
			: new java.util.concurrent.CompletionException(new java.net.http.WebSocketHandshakeException(new Refusal(status, retryAfter))));
	}

	private record Refusal(int statusCode, String retryAfter) implements java.net.http.HttpResponse<Object> {
		@Override public java.net.http.HttpRequest request() { return null; }
		@Override public java.util.Optional<java.net.http.HttpResponse<Object>> previousResponse() { return java.util.Optional.empty(); }
		@Override public java.net.http.HttpHeaders headers() {
			return java.net.http.HttpHeaders.of(retryAfter.isEmpty() ? java.util.Map.of() : java.util.Map.of("Retry-After", List.of(retryAfter)), (a, b) -> true);
		}
		@Override public Object body() { return null; }
		@Override public java.util.Optional<javax.net.ssl.SSLSession> sslSession() { return java.util.Optional.empty(); }
		@Override public java.net.URI uri() { return java.net.URI.create("wss://backend.example/api/v3/stream"); }
		@Override public java.net.http.HttpClient.Version version() { return java.net.http.HttpClient.Version.HTTP_1_1; }
	}

	private void awaitDepartures(int count) {
		long deadline = System.nanoTime() + 5_000_000_000L;
		while (departed.size() < count && System.nanoTime() < deadline) Thread.onSpinWait();
		assertEquals(count, departed.size());
	}

	private Socket connect(String ready) {
		int before = attempts.size();
		for (long end = now + 600_000; attempts.size() == before && now < end; now += 50) live.tick(token);
		return open(ready);
	}

	private Socket open(String ready) {
		Attempt attempt = attempts.get(attempts.size() - 1);
		attempt.opened = true;
		attempt.socket = new Socket(attempt.listener);
		attempt.listener.onOpen(attempt.socket);
		attempt.future.complete(attempt.socket);
		if (ready != null) attempt.socket.text(ready);
		return attempt.socket;
	}

	private void awaitAttempt() {
		int before = attempts.size();
		for (long end = now + 600_000; attempts.size() == before && now < end; ) { now += 50; live.tick(token); }
		assertEquals(before + 1, attempts.size(), "never reconnected");
	}

	private void run(long millis) {
		int before = attempts.size();
		for (long end = now + millis; now < end && attempts.size() == before; now += 50) live.tick(token);
	}

	private static SharingWorldContext place(String world, String dimension, String instance) {
		return new SharingWorldContext("play.example", world, dimension, instance, List.of("Player"));
	}

	private static final class Assertions {
		static void unexpected() { fail("left without a reason"); }
	}

	private static final class Attempt {
		final WebSocket.Listener listener;
		final CompletableFuture<WebSocket> future;
		boolean opened;
		Socket socket;
		Attempt(WebSocket.Listener listener, CompletableFuture<WebSocket> future) { this.listener = listener; this.future = future; }
	}

	private static final class Socket implements WebSocket {
		final Listener listener;
		final List<String> sent = new ArrayList<>();
		boolean aborted;
		Socket(Listener listener) { this.listener = listener; }
		void text(String value) { listener.onText(this, value, true); }
		@Override public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) { sent.add(data.toString()); return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPing(ByteBuffer data) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPong(ByteBuffer data) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendClose(int code, String reason) { return CompletableFuture.completedFuture(this); }
		@Override public void request(long n) { }
		@Override public String getSubprotocol() { return ""; }
		@Override public boolean isOutputClosed() { return aborted; }
		@Override public boolean isInputClosed() { return aborted; }
		@Override public void abort() { aborted = true; }
	}
}
