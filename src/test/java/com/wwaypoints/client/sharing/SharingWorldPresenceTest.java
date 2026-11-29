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
	private final List<String> notices = new ArrayList<>();
	private final List<Attempt> attempts = new ArrayList<>();
	private final List<SharingWorldContext> departures = new ArrayList<>();
	private final List<CompletableFuture<Void>> departed = new ArrayList<>();
	private final List<SharingWorldContext> rest = new ArrayList<>();
	private final SharingLiveConnection live = new SharingLiveConnection((t, listener) -> {
		Attempt attempt = new Attempt(listener, new CompletableFuture<>());
		attempts.add(attempt);
		return attempt.future;
	}, () -> now, () -> jitter);
	private final SharingAccountStream stream = new SharingAccountStream(null, live);
	private final SharingPresenceWithdrawal withdrawal = new SharingPresenceWithdrawal((t, context) -> {
		departures.add(context);
		departed.add(new CompletableFuture<>());
		return departed.get(departed.size() - 1);
	}, () -> now, () -> 0);
	private final SharingWorldPresence presence = new SharingWorldPresence(stream, withdrawal, (t, context) -> {
		rest.add(context);
		return CompletableFuture.completedFuture(true);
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
		presence.joined(false);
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
		presence.joined(true);
		assertTrue(socket.aborted);
	}

	@Test void joiningAfterAnOrdinaryLeaveDoesNotCloseTheNewSocket() {
		connect(OLD);
		presence.left(HOME);
		run(60_000);
		Socket socket = open(OLD);
		presence.joined(false);
		assertFalse(socket.aborted);
		assertEquals(2, attempts.size());
	}

	@Test void aRejoinRightAfterPublishesOverHttpUntilTheSocketIsBack() {
		connect(OLD);
		presence.left(HOME);
		departed.get(0).complete(null);
		presence.joined(false);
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
			// An invalid context only ticks; a dimension change only reports.
			if (i % 2 == 0) assertTrue(presence.admitWorld(Assertions::unexpected));
			else presence.report(token, place("home", "dim" + i, "i-" + i));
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
		departed.get(0).completeExceptionally(new java.io.IOException("lost"));
		now += 2_000;
		withdrawal.tick(token, account);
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

	@Test void paceSurvivesTheCloseAndGovernsTheReconnect() {
		connect(OLD.replace("7000", "45000"));
		now += 50_000;
		presence.left(HOME);
		assertEquals(45_000, live.pace().reconnectMillis());
		long left = now;
		awaitAttempt();
		assertEquals(45_000, now - left);
	}

	@Test void failuresAndBackoffSurviveTheClose() {
		for (int drop = 0; drop < 4; drop++) {
			Socket socket = connect(BARE);
			socket.listener.onClose(socket, 1006, "");
		}
		connect(BARE);
		long left = now;
		presence.left(HOME);
		awaitAttempt();
		assertEquals(80_000, now - left, "four quick drops had doubled the 5 s wait four times");
	}

	@Test void jitterSpreadsAServerRestart() {
		jitter = 999;
		connect(BARE);
		now += 600_000;
		long left = now;
		presence.left(HOME);
		awaitAttempt();
		assertTrue(now - left > 14_000);
	}

	/** Leaving on every tick, whatever stage the connection has reached: six handshakes a minute. */
	@Test void leavingOnEveryTickIsBoundedToSixHandshakesAMinute() {
		for (int stage = 0; stage < 3; stage++) {
			attempts.clear();
			live.tick("");
			now += 600_000;
			List<Long> times = new ArrayList<>();
			for (long end = now + 600_000; now < end; now += 50) {
				int before = attempts.size();
				live.tick(token);
				if (attempts.size() > before) times.add(now);
				Attempt last = attempts.get(attempts.size() - 1);
				if (stage == 0 && !last.opened) open(BARE);
				if (stage == 1 && !last.opened) open(null);
				presence.left(HOME);
				presence.joined(false);
				if (stage == 2 && !last.opened) open(null);
			}
			assertTrue(times.size() > 30, "stopped reconnecting: " + times);
			for (long from : times) {
				long minute = times.stream().filter(t -> t >= from && t < from + 60_000).count();
				assertTrue(minute <= 6, "stage " + stage + ": " + minute + " handshakes in a minute");
			}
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

	/** Source text only: the service itself needs a running game. */
	@Test void theServiceDelegatesToThisSeam() throws Exception {
		String service = Files.readString(Path.of("src/client/java/com/wwaypoints/client/sharing/WaypointSharingService.java"));
		for (String wiring : List.of("worldPresence.joined(lastContext != null)", "worldPresence.left(disconnectContext)",
			"new SharingPresenceCache(worldPresence::report", "worldPresence.admitWorld(this::onWorldDisconnect)",
			"worldPresence.admitAnywhere(this::onWorldDisconnect)"))
			assertTrue(service.contains(wiring), wiring);
		for (String bypass : List.of("api.disconnectPresence(token", "stream.leaveWorld", "stream.suspend", "stream.presence("))
			assertFalse(service.contains(bypass), bypass);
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
