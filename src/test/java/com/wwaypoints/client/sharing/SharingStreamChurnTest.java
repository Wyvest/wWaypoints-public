package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The 0.9.1 reconnect storm: one client opened tens of thousands of stream
 * connections in hours, several at once, most closed right after the ready frame,
 * while its HTTP presence ran at the idle default because pace never survived.
 *
 * Each scenario drives the connection the way WaypointSharingService and
 * SharingAccountStream now do and bounds the handshakes it can produce.
 */
class SharingStreamChurnTest {
	private static final long TICK_MS = 50L;
	private static final String READY_WITH_PACE = "{\"type\":\"ready\",\"features\":[\"presence\",\"roster\"],"
		+ "\"roster\":{\"rev\":1,\"players\":[]},\"pace\":{\"presence_ms\":15000,\"read_ms\":8000,\"reconnect_ms\":20000}}";

	@AfterEach void restore() {
		SharingLiveConnection.noticeSink(null);
		SharingStreamPace.reset();
		SharingHttpPace.reset();
	}

	@Test void worldJoinsAndLeavesKeepOneSocketAndTheBackendPace() {
		Harness h = new Harness();
		h.tick();
		FakeSocket socket = h.open(0);
		socket.text(READY_WITH_PACE);
		for (int i = 0; i < 200; i++) {
			// What onWorldJoin / onWorldDisconnect do now, followed by ordinary ticks.
			h.connection.worldChanged();
			h.advance(TICK_MS);
			h.tick();
		}
		assertEquals(1, h.attempts.size(), "a world change reconnected the account socket");
		assertFalse(socket.aborted);
		assertTrue(h.connection.connected());
		assertEquals(new SharingStreamPace(15_000L, 8_000L, 20_000L), h.connection.pace());
		assertEquals(h.connection.pace(), SharingStreamPace.current());
	}

	@Test void aFlickeringWorldContextNeverTouchesTheSocket() {
		Harness h = new Harness();
		h.tick();
		FakeSocket socket = h.open(0);
		socket.text(READY_WITH_PACE);
		// The service now ticks the stream whether or not the context is valid.
		for (int i = 0; i < 12_000; i++) {
			if (i % 2 == 0) h.connection.worldChanged();
			h.advance(TICK_MS);
			h.tick();
			socket.listener.onPing(socket, ByteBuffer.allocate(0));
		}
		assertEquals(1, h.attempts.size());
		assertFalse(socket.aborted);
	}

	@Test void theServiceResetsTheStreamOnlyForTheAccount() throws Exception {
		String service = Files.readString(Path.of("src/client/java/com/wwaypoints/client/sharing/WaypointSharingService.java"));
		assertFalse(service.contains("stream.reset()"),
			"world join/leave, an invalid context or a closed gate must not reset the account stream");
		String stream = Files.readString(Path.of("src/client/java/com/wwaypoints/client/sharing/SharingAccountStream.java"));
		assertFalse(stream.contains("live.reset();\n\t\t\treturn 0;"), "a signed-out menu tick must not reset every tick");
	}

	@Test void quickDropsAfterReadyEscalateAndStayWithinTheHandshakeBound() {
		Harness h = new Harness();
		// Worst case: every socket opens, sends ready and is closed at once, forever.
		h.autoOpen = socket -> {
			socket.text("{\"type\":\"ready\"}");
			socket.listener.onClose(socket, 1006, "");
		};
		List<Long> times = new ArrayList<>();
		for (long t = 0; t <= 600_000L; t += TICK_MS) {
			h.now.set(t);
			int before = h.attempts.size();
			h.tick();
			if (h.attempts.size() > before) times.add(t);
		}
		long firstMinute = times.stream().filter(t -> t < 60_000L).count();
		assertTrue(firstMinute <= 4, "handshakes in the first minute: " + times);
		assertTrue(times.size() <= 8, "handshakes in ten minutes: " + times);
		for (int i = 2; i < times.size(); i++) {
			assertTrue(times.get(i) - times.get(i - 1) > times.get(i - 1) - times.get(i - 2) || times.get(i) - times.get(i - 1) >= 300_000L,
				"the gap did not grow: " + times);
		}
		assertTrue(h.maxInFlight <= 1);
	}

	@Test void quickDropsAreSpreadByJitter() {
		long[] second = new long[2];
		long[] jitter = {0L, 999L};
		for (int run = 0; run < 2; run++) {
			Harness h = new Harness(jitter[run]);
			h.autoOpen = socket -> {
				socket.text("{\"type\":\"ready\"}");
				socket.listener.onClose(socket, 1006, "");
			};
			for (long t = 0; t <= 120_000L && h.attempts.size() < 3; t += TICK_MS) {
				h.now.set(t);
				h.tick();
				if (h.attempts.size() == 3) second[run] = t;
			}
		}
		assertTrue(second[1] >= second[0] * 2, "jitter did not widen the window: " + second[0] + " vs " + second[1]);
	}

	@Test void onlyAConnectionThatStaysUpClearsTheBackoff() {
		Harness h = new Harness();
		h.autoOpen = socket -> {
			socket.text("{\"type\":\"ready\"}");
			socket.listener.onClose(socket, 1006, "");
		};
		for (long t = 0; t < 40_000L; t += TICK_MS) { h.now.set(t); h.tick(); }
		assertEquals(4, h.attempts.size(), "attempts at 0, 5, 15 and 35 seconds");
		// The next socket survives past the stability window, then drops.
		h.autoOpen = socket -> socket.text("{\"type\":\"ready\"}");
		long t = h.now.get();
		while (h.attempts.size() < 5) { t += TICK_MS; h.now.set(t); h.tick(); }
		FakeSocket stable = h.sockets.get(h.sockets.size() - 1);
		for (long end = t + SharingLiveConnection.STABLE_MS + 1_000L; t < end; t += 10_000L) {
			h.now.set(t);
			stable.listener.onPing(stable, ByteBuffer.allocate(0));
			h.tick();
		}
		long droppedAt = t;
		h.now.set(droppedAt);
		stable.listener.onClose(stable, 1001, "");
		h.now.set(droppedAt + 4_999L);
		h.tick();
		assertEquals(5, h.attempts.size());
		h.now.set(droppedAt + 5_000L);
		h.tick();
		assertEquals(6, h.attempts.size(), "a healthy connection's drop retries at the base delay");
	}

	@Test void aSupersededHandshakeBlocksTheNextUntilItEnds() {
		Harness h = new Harness();
		h.tick();
		assertEquals(1, h.attempts.size());
		// Every way a handshake can be superseded while it is still in flight.
		for (int i = 0; i < 100; i++) {
			if (i % 3 == 0) h.connection.suspend();
			if (i % 3 == 1) h.connection.tick(i % 2 == 0 ? "account-a" : "account-b");
			h.advance(TICK_MS);
			h.tick();
		}
		assertEquals(1, h.attempts.size(), "a second handshake started while the first was in flight");
		FakeSocket late = h.open(0);
		assertTrue(late.aborted, "a superseded handshake must not install its socket");
		assertEquals(0, h.connection.takeRefresh());
		h.advance(60_000L);
		h.tick();
		h.tick();
		assertEquals(2, h.attempts.size(), "exactly one new handshake once the old one ended");
		assertTrue(h.maxInFlight <= 1);
	}

	@Test void aHandshakeThatNeverEndsBlocksForABoundedTime() {
		Harness h = new Harness();
		h.tick();
		h.connection.tick("account-b");
		h.connection.tick("account-a");
		h.advance(SharingLiveConnection.SUPERSEDED_HANDSHAKE_MS - 1);
		h.tick();
		assertEquals(1, h.attempts.size());
		h.advance(1);
		h.tick();
		assertEquals(2, h.attempts.size());
	}

	@Test void aFlappingLaunchGateCannotReconnectEveryTick() {
		AtomicBoolean gate = new AtomicBoolean(true);
		Harness h = new Harness(0L, gate);
		h.autoOpen = socket -> socket.text(READY_WITH_PACE);
		List<Long> times = new ArrayList<>();
		for (long t = 0; t <= 600_000L; t += TICK_MS) {
			h.now.set(t);
			gate.set((t / TICK_MS) % 2 == 0);
			// What the service does while the gate is closed.
			if (!gate.get()) h.connection.suspend();
			int before = h.attempts.size();
			h.tick();
			if (h.attempts.size() > before) times.add(t);
		}
		assertTrue(times.size() <= 8, "handshakes in ten minutes of gate flaps: " + times);
		assertTrue(times.stream().filter(t -> t < 60_000L).count() <= 3, "first minute: " + times);
		assertEquals(new SharingStreamPace(15_000L, 8_000L, 20_000L), h.connection.pace(), "a gate closure dropped the backend pace");
		assertTrue(h.maxInFlight <= 1);
	}

	@Test void aRetiredReleaseClosesAndStaysClosed() {
		Harness h = new Harness();
		h.connection.onRetired(() -> { });
		h.tick();
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}");
		socket.text("{\"type\":\"deprecated\"}");
		for (int i = 0; i < 1_000; i++) { h.advance(1_000L); h.tick(); }
		assertEquals(1, h.attempts.size());
		assertFalse(h.connection.connected());
	}

	@Test void onlyAnAccountChangeResetsBackoffAndPace() {
		Harness h = new Harness();
		h.autoOpen = socket -> {
			socket.text(READY_WITH_PACE);
			socket.listener.onClose(socket, 1006, "");
		};
		for (long t = 0; t < 30_000L; t += TICK_MS) { h.now.set(t); h.tick(); }
		assertEquals(2, h.attempts.size(), "the backend's 20s reconnect pace held between attempts");
		assertEquals(20_000L, h.connection.pace().reconnectMillis());
		h.autoOpen = null;
		h.connection.tick("account-b");
		assertEquals(3, h.attempts.size(), "a different account connects without inheriting the backoff");
		assertEquals(SharingStreamPace.DEFAULT, h.connection.pace());
	}

	@Test void httpPaceAppliesWhileTheStreamIsDownAndTheStreamWinsWhenUp() {
		Harness h = new Harness();
		SharingHttpPace.observe("presence_ms=45000, reconnect_ms=60000");
		h.tick();
		assertEquals(45_000L, h.connection.pace().presenceMillis());
		assertEquals(60_000L, h.connection.pace().reconnectMillis());
		assertEquals(SharingStreamPace.DEFAULT.readMillis(), h.connection.pace().readMillis());
		assertEquals(h.connection.pace(), SharingStreamPace.current());
		// The handshake fails; the HTTP-served reconnect pace governs the retry.
		h.attempts.get(0).future.completeExceptionally(new IllegalStateException("offline"));
		h.advance(59_999L);
		h.tick();
		assertEquals(1, h.attempts.size());
		h.advance(1L);
		h.tick();
		h.open(1).text(READY_WITH_PACE);
		SharingHttpPace.observe("{\"presence_ms\":90000}");
		h.tick();
		assertEquals(15_000L, h.connection.pace().presenceMillis(), "a live stream's pace takes precedence");
	}

	@Test void httpPaceHeaderIsParsedDefensively() {
		for (String ignored : new String[]{null, "", "   ", "garbage", "{", "[1]", "{}", "presence_ms=-5", "presence_ms=abc",
			"x".repeat(600), "presence ms=5000", "presence_ms=99999999999999"}) {
			assertNull(SharingHttpPace.parse(ignored), String.valueOf(ignored));
		}
		assertEquals(30_000L, SharingHttpPace.parse("presence_ms=30000; level=2").get("presence_ms").getAsLong());
		var clamped = SharingStreamPace.parse(SharingHttpPace.parse("{\"presence_ms\":5,\"reconnect_ms\":99999999}"), SharingStreamPace.DEFAULT);
		assertEquals(1_000L, clamped.presenceMillis());
		assertEquals(120_000L, clamped.reconnectMillis());
		// No header at all leaves everything as it was.
		SharingHttpPace.observe(null);
		assertNull(SharingHttpPace.take(SharingStreamPace.DEFAULT));
	}

	@Test void httpPresenceIsFlooredForTabListChangesButNotForMoves() {
		assertEquals(30_000L, SharingPresenceSchedule.visibleOnlySpacing(false, SharingStreamPace.DEFAULT.presenceMillis()));
		assertEquals(30_000L, SharingPresenceSchedule.visibleOnlySpacing(false, 45_000L), "level 2 equals the backend 45 s liveness window");
		assertEquals(30_000L, SharingPresenceSchedule.visibleOnlySpacing(false, 120_000L));
		assertEquals(5_000L, SharingPresenceSchedule.visibleOnlySpacing(true, 5_000L));
		long spacing = SharingPresenceSchedule.visibleOnlySpacing(false, SharingStreamPace.DEFAULT.presenceMillis());
		var schedule = new SharingPresenceSchedule();
		int published = 0;
		long now = 0;
		SharingWorldContext previous = null;
		// The tab list changes every second for ten minutes.
		for (int second = 0; second < 600; second++, now += 1_000L) {
			SharingWorldContext context = world("overworld", "Host", "Guest" + second);
			long request = schedule.begin(context, now, spacing);
			if (request != 0) { published++; schedule.completed(request, true, now + 100); }
			previous = context;
		}
		assertTrue(published <= 21, "tab-list-only HTTP presence ran " + published + " times in ten minutes");
		// A dimension change still goes at once.
		long moved = schedule.begin(world("nether", "Host", previous.visiblePlayers().get(1)), now, spacing);
		assertNotEquals(0, moved);
	}

	@Test void aWorldChangeHidesTheOldRosterUntilTheNewPresenceIsAcknowledged() {
		var roster = new SharingRoster();
		var snapshot = com.google.gson.JsonParser.parseString(
			"{\"rev\":3,\"players\":[{\"u\":1,\"n\":\"OldWorldPlayer\",\"id\":\"\",\"p\":false}]}");
		roster.install(snapshot);
		assertEquals(1, roster.players().orElseThrow().size());
		roster.awaitReport();
		assertTrue(roster.players().isEmpty());
		roster.require(3);
		assertEquals(1, roster.players().orElseThrow().size());
	}

	@Test void anAnswerToTheOldWorldsReportDoesNotRevealTheOldRoster() {
		Harness h = new Harness();
		h.tick();
		FakeSocket socket = h.open(0);
		socket.text(READY_WITH_PACE.replace("\"players\":[]", "\"players\":[{\"u\":7,\"n\":\"OldWorldPlayer\"}]"));
		assertEquals(1, h.connection.rosterPlayers("account-a").orElseThrow().size());
		assertNotNull(h.connection.sendPresence("account-a", world("overworld", "Host")));
		h.connection.worldChanged();
		socket.text("{\"type\":\"presence_ack\",\"seq\":1,\"roster_rev\":1}");
		assertTrue(h.connection.rosterPlayers("account-a").isEmpty(), "the old world's answer revealed its roster");
		assertNotNull(h.connection.sendPresence("account-a", world("nether", "Host")));
		socket.text("{\"type\":\"presence_ack\",\"seq\":2,\"roster_rev\":1}");
		assertTrue(h.connection.rosterPlayers("account-a").isPresent());
		assertTrue(h.connection.carriesPresence());
	}

	@Test void anHttpPlayerOnABusyServerStaysInsideTheBackendsLivenessWindowAtLevelTwo() {
		var schedule = new SharingPresenceSchedule();
		long spacing = SharingPresenceSchedule.visibleOnlySpacing(false, 45_000L);
		long last = 0;
		for (long now = 0; now < 600_000; now += TICK_MS) {
			long request = schedule.begin(world("overworld", "Host", "Guest" + now / 1_000), now, spacing);
			if (request == 0) continue;
			assertTrue(now - last <= 31_000, "gap " + (now - last));
			last = now;
			schedule.completed(request, true, now);
		}
		assertTrue(last > 560_000);
	}

	/** Not an endorsement: as on 0.9.1, only an open socket keeps an unchanging player live. */
	@Test void anUnchangingHttpPlayerSendsNothingMoreExactlyAsBefore() {
		var schedule = new SharingPresenceSchedule();
		var still = world("overworld", "Host");
		schedule.completed(schedule.begin(still, 0, 30_000L), true, 0);
		for (long now = 0; now < 600_000; now += 1_000) assertEquals(0, schedule.begin(still, now, 30_000L));
	}

	@Test void headersSeenWhileTheStreamWasUpAreIgnoredAfterItDrops() {
		Harness h = new Harness();
		h.tick();
		FakeSocket socket = h.open(0);
		socket.text(READY_WITH_PACE);
		h.tick();
		SharingHttpPace.observe("presence_ms=90000");
		socket.listener.onClose(socket, 1006, "");
		h.tick();
		assertEquals(15_000L, h.connection.pace().presenceMillis(), "a header older than the drop was applied");
		SharingHttpPace.observe("presence_ms=20000");
		h.tick();
		assertEquals(20_000L, h.connection.pace().presenceMillis());
	}

	@Test void headersOlderThanTheReadyFrameDoNotOutliveIt() {
		Harness h = new Harness();
		h.tick();
		SharingHttpPace.observe("presence_ms=90000");
		FakeSocket socket = h.open(0);
		socket.text(READY_WITH_PACE);
		socket.listener.onClose(socket, 1006, "");
		h.tick();
		assertEquals(15_000L, h.connection.pace().presenceMillis());
	}

	@Test void headersSeenWhileTheStreamWasUpAreIgnoredAfterASuspension() {
		Harness h = new Harness();
		h.tick();
		h.open(0).text(READY_WITH_PACE);
		SharingHttpPace.observe("presence_ms=90000");
		h.connection.suspend();
		h.tick();
		assertEquals(15_000L, h.connection.pace().presenceMillis());
	}

	@Test void openingTheListRepairsMissedChangesOnlyWhileDisconnected() {
		Harness h = new Harness();
		var stream = new SharingAccountStream(null, h.connection);
		var reads = new PushRefreshSchedule();
		h.tick();
		stream.refreshOnListOpen(reads, false);
		var first = reads.begin(0, 3_000);
		assertEquals(SharingLiveConnection.INBOX | SharingLiveConnection.FOLDERS, first.scope());
		reads.complete(first, false, 1, 0);
		stream.refreshOnListOpen(reads, true);
		assertNull(reads.begin(2_999));
		var inbox = reads.begin(3_000);
		assertEquals(SharingLiveConnection.INBOX, inbox.scope());
		reads.complete(inbox, false, 3_001, 0);
		assertNull(reads.begin(86_400_000), "no idle polling");
		h.open(0).text(READY_WITH_PACE);
		stream.refreshOnListOpen(reads, false);
		assertFalse(reads.requested());
		stream.block();
		stream.refreshOnListOpen(reads, false);
		assertFalse(reads.requested());
	}

	@Test void aPolicyBlockClosesTheSocketOnceAndResumesOnceWithAFullRead() {
		Harness h = new Harness();
		SharingAccountStream stream = new SharingAccountStream(null, h.connection);
		h.tick();
		FakeSocket socket = h.open(0);
		socket.text(READY_WITH_PACE);
		h.connection.takeRefresh();
		assertTrue(stream.block());
		assertTrue(socket.aborted, "a forbidding server must not keep an unticked socket");
		for (int i = 0; i < 1_200; i++) {
			assertFalse(stream.block(), "per-tick enforcement acted again");
			h.advance(TICK_MS);
			assertEquals(0, stream.tick("account-a"));
		}
		assertEquals(1, h.attempts.size());
		stream.unblock();
		h.tick();
		assertEquals(2, h.attempts.size(), "did not resume");
		h.open(1).text(READY_WITH_PACE);
		assertTrue(h.connection.connected());
		assertEquals(SharingLiveConnection.ALL, h.connection.takeRefresh() & SharingLiveConnection.ALL);
		h.tick();
		assertEquals(2, h.attempts.size());
		assertEquals(20_000L, h.connection.pace().reconnectMillis());
	}

	@Test void hoppingThroughForbiddingServersStaysRateBounded() {
		Harness h = new Harness();
		SharingAccountStream stream = new SharingAccountStream(null, h.connection);
		h.autoOpen = socket -> socket.text("{\"type\":\"ready\"}");
		for (long t = 0; t < 60_000L; t += TICK_MS) {
			h.now.set(t);
			if ((t / TICK_MS) % 2 == 0) { stream.unblock(); h.tick(); } else stream.block();
		}
		assertTrue(h.sockets.get(0).aborted, "the block did not close the socket");
		assertTrue(h.attempts.size() <= 4, "handshakes in a minute: " + h.attempts.size());
	}

	@Test void aHealthySocketSuspendedResumesAtTheBaseDelay() {
		Harness h = new Harness();
		h.autoOpen = socket -> { socket.text("{\"type\":\"ready\"}"); socket.listener.onClose(socket, 1006, ""); };
		for (long t = 0; t < 40_000L; t += TICK_MS) { h.now.set(t); h.tick(); }
		h.autoOpen = socket -> socket.text("{\"type\":\"ready\"}");
		h.now.set(75_000L);
		h.tick();
		assertEquals(5, h.attempts.size());
		h.now.set(75_000L + SharingLiveConnection.STABLE_MS);
		h.connection.suspend();
		h.advance(5_000L);
		h.tick();
		assertEquals(6, h.attempts.size(), "a closed gate inherited the backoff of an outage long over");
	}

	@Test void aSuspensionDoesNotLoseAChangeNobodyReadYet() {
		Harness h = new Harness();
		h.tick();
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\",\"rev\":1,\"party\":1,\"folders\":1,\"client\":1}");
		h.connection.takeRefresh();
		socket.text("{\"type\":\"changed\",\"kind\":\"folders\",\"rev\":2}");
		h.connection.suspend();
		h.advance(60_000L);
		h.tick();
		h.open(1).text("{\"type\":\"ready\",\"rev\":1,\"party\":1,\"folders\":2,\"client\":1}");
		assertTrue((h.connection.takeRefresh() & SharingLiveConnection.FOLDERS) != 0, "the folder change was lost");
	}

	private static SharingWorldContext world(String dimension, String... players) {
		return new SharingWorldContext("server", "world", dimension, "instance", List.of(players));
	}

	private static final class Harness {
		final AtomicLong now = new AtomicLong();
		final List<Attempt> attempts = new ArrayList<>();
		final List<FakeSocket> sockets = new ArrayList<>();
		final SharingLiveConnection connection;
		java.util.function.Consumer<FakeSocket> autoOpen;
		int inFlight;
		int maxInFlight;

		Harness() { this(0L, new AtomicBoolean(true)); }

		Harness(long jitter) { this(jitter, new AtomicBoolean(true)); }

		Harness(long jitter, AtomicBoolean gate) {
			SharingLiveConnection.noticeSink(new SharingLiveConnection.NoticeSink() {
				public void connected(boolean recovered) { }
				public void dropped() { }
				public void exhausted() { }
			});
			connection = new SharingLiveConnection((token, listener) -> {
				Attempt attempt = new Attempt(listener, new CompletableFuture<>());
				attempts.add(attempt);
				maxInFlight = Math.max(maxInFlight, ++inFlight);
				attempt.future.whenComplete((ignored, error) -> inFlight--);
				return attempt.future;
			}, now::get, () -> jitter, gate::get);
		}

		void tick() {
			int before = attempts.size();
			connection.tick("account-a");
			if (autoOpen != null && attempts.size() > before) autoOpen.accept(open(attempts.size() - 1));
		}

		void advance(long millis) { now.addAndGet(millis); }

		FakeSocket open(int index) {
			Attempt attempt = attempts.get(index);
			FakeSocket socket = new FakeSocket(attempt.listener);
			sockets.add(socket);
			attempt.listener.onOpen(socket);
			attempt.future.complete(socket);
			return socket;
		}
	}

	private record Attempt(WebSocket.Listener listener, CompletableFuture<WebSocket> future) { }

	private static final class FakeSocket implements WebSocket {
		final Listener listener;
		boolean aborted;
		FakeSocket(Listener listener) { this.listener = listener; }
		void text(String value) { listener.onText(this, value, true); }
		@Override public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPing(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPong(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendClose(int statusCode, String reason) { return CompletableFuture.completedFuture(this); }
		@Override public void request(long n) { }
		@Override public String getSubprotocol() { return ""; }
		@Override public boolean isOutputClosed() { return aborted; }
		@Override public boolean isInputClosed() { return aborted; }
		@Override public void abort() { aborted = true; }
	}
}
