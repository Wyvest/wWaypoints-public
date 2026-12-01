package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class SharingLiveConnectionTest {
	@Test void sessionExpiryRequestsAccountValidationWithoutResourcePolling() {
		Harness h = new Harness();
		h.connection.tick("account");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		h.connection.takeRefresh();
		socket.listener.onClose(socket, 1008, "session_expired");
		assertEquals(SharingLiveConnection.CLIENT, h.connection.takeRefresh());
		assertFalse(h.connection.connected());
	}
	@Test
	void waypointEditsRefreshOnlyTheChangedKindOfFolder() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\",\"rev\":1,\"party\":1,\"folders\":1,\"client\":1}", true);
		assertEquals(initialRefresh(), h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"kind\":\"party\",\"rev\":2}", true);
		assertEquals(SharingLiveConnection.PARTY, h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"kind\":\"folders\",\"rev\":2}", true);
		assertEquals(SharingLiveConnection.FOLDERS, h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"kind\":\"party\",\"rev\":3}", true);
		socket.text("{\"type\":\"changed\",\"kind\":\"folders\",\"rev\":3}", true);
		assertEquals(SharingLiveConnection.PARTY | SharingLiveConnection.FOLDERS, h.connection.takeRefresh());
	}

	/**
	 * The point of v2. A signal naming a revision this client already holds is
	 * usually its own write coming back, and re-reading to be told nothing
	 * changed is exactly the traffic the stream exists to remove.
	 */
	@Test
	void signalsForAnAlreadyHeldRevisionCauseNoRefresh() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\",\"rev\":5,\"party\":7,\"folders\":9,\"client\":3}", true);
		assertEquals(initialRefresh(), h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"kind\":\"party\",\"rev\":7}", true);
		assertEquals(0, h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"kind\":\"folders\",\"rev\":9}", true);
		assertEquals(0, h.connection.takeRefresh());
		// A revision that genuinely moved still refreshes.
		socket.text("{\"type\":\"changed\",\"kind\":\"party\",\"rev\":8}", true);
		assertEquals(SharingLiveConnection.PARTY, h.connection.takeRefresh());
	}

	/**
	 * The account channel is separate from the sharing resources: it means the
	 * entitlement moved or a message is waiting, and must not be folded into a
	 * resource refresh.
	 */
	@Test
	void accountChannelIsReportedSeparatelyFromSharingResources() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\",\"rev\":1,\"party\":1,\"folders\":1,\"client\":1}", true);
		h.connection.takeRefresh();
		socket.text("{\"type\":\"changed\",\"kind\":\"client\",\"rev\":2}", true);
		assertEquals(SharingLiveConnection.CLIENT, h.connection.takeRefresh());
		assertEquals(0, h.connection.takeRefresh());
	}

	/**
	 * An unchanged reconnect only reports socket establishment, so presence can
	 * be registered once without pretending that sharing data changed.
	 */
	@Test
	void reconnectWithUnchangedRevisionsOnlyReportsSocketEstablishment() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket first = h.open(0);
		String ready = "{\"type\":\"ready\",\"rev\":4,\"party\":4,\"folders\":4,\"client\":4}";
		first.text(ready, true);
		assertEquals(initialRefresh(), h.connection.takeRefresh());
		first.listener.onClose(first, 1000, "");
		assertEquals(0, h.connection.takeRefresh(), "disconnect is not a data invalidation");
		h.now.set(h.now.get() + 120_000L);
		h.connection.tick("account-a");
		FakeSocket second = h.open(1);
		second.text(ready, true);
		assertEquals(SharingLiveConnection.OPENED, h.connection.takeRefresh());
	}

	/**
	 * A first connection must read the account channel as well as the sharing
	 * resources. Nothing else ever asks: there is no timer in this path, so if
	 * the opening frame does not request it, a launch never learns that a
	 * message is waiting.
	 */
	@Test
	void firstConnectionAlsoReadsTheAccountChannel() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\",\"rev\":1,\"party\":1,\"folders\":1,\"client\":1}", true);
		int refresh = h.connection.takeRefresh();
		assertTrue((refresh & SharingLiveConnection.CLIENT) != 0, "opening frame must request the account channel");
		assertTrue((refresh & SharingLiveConnection.ALL) == SharingLiveConnection.ALL, "opening frame must request the sharing resources");
		assertTrue((refresh & SharingLiveConnection.PRESENCE) != 0, "opening frame must establish discovery presence");
		assertTrue((refresh & SharingLiveConnection.OPENED) != 0, "opening frame must report socket establishment");
	}

	/**
	 * A message frame carries a 120-character title and a body of up to 1,000,
	 * so a full one is well over the old 1,024-character frame limit. Exceeding
	 * that limit does not drop the frame, it kills the socket, so a long message
	 * would have taken live sharing down with it.
	 */
	@Test
	void aFullSizeMessageFrameDoesNotKillTheConnection() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		assertTrue(h.connection.connected());
		String title = "t".repeat(120);
		String body = "b".repeat(1_000);
		socket.text("{\"type\":\"message\",\"id\":\"" + "a".repeat(32)
			+ "\",\"kind\":\"normal\",\"title\":\"" + title + "\",\"body\":\"" + body + "\"}", true);
		assertTrue(h.connection.connected(), "a full-size message must not close the stream");
		assertFalse(socket.aborted, "a full-size message must not abort the socket");
	}

	@Test
	void waitsForReadyThenCoalescesFragmentedRefreshHints() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		assertFalse(h.connection.connected());
		socket.text("{\"type\":\"rea", false);
		assertEquals(0, h.connection.takeRefresh());
		socket.text("dy\"}", true);
		assertTrue(h.connection.connected());
		assertTrue(h.connection.takeRefresh() != 0);
		socket.text("{\"type\":\"changed\"}", true);
		socket.text("{\"type\":\"changed\"}", true);
		assertTrue(h.connection.takeRefresh() != 0);
		assertEquals(0, h.connection.takeRefresh());
	}

	@Test
	void connectionLossOnlyBacksOffReconnectionWithoutRequestingResourceReads() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		h.connection.takeRefresh();
		socket.listener.onError(socket, new IllegalStateException("disconnected"));
		assertFalse(h.connection.connected());
		assertEquals(0, h.connection.takeRefresh());
		h.connection.tick("account-a");
		assertEquals(1, h.attempts.size());
		// The first retry waits the backend's default reconnect pace, and each
		// failure doubles the wait rather than hammering a struggling backend.
		h.now.set(4_999L);
		h.connection.tick("account-a");
		assertEquals(1, h.attempts.size());
		h.now.set(5_000L);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size());
		h.attempts.get(1).future.completeExceptionally(new IllegalStateException("offline"));
		h.now.set(14_999L);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size());
		h.now.set(15_000L);
		h.connection.tick("account-a");
		assertEquals(3, h.attempts.size());
	}

	@Test
	void lateHandshakeAndCallbacksCannotAttachPreviousAccount() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		h.connection.tick("account-b");
		assertEquals(1, h.attempts.size(), "a superseded handshake still in flight blocks the next one");
		FakeSocket old = h.open(0);
		assertTrue(old.aborted);
		h.connection.tick("account-b");
		FakeSocket current = h.open(1);
		current.text("{\"type\":\"ready\"}", true);
		h.connection.takeRefresh();
		old.text("{\"type\":\"changed\"}", true);
		old.listener.onClose(old, 1000, "old account closed");
		assertTrue(h.connection.connected());
		assertEquals(0, h.connection.takeRefresh());
		h.connection.reset();
		assertTrue(current.aborted);
		assertFalse(h.connection.connected());
	}

	@Test
	void backendProtocolPingMaintainsTheIdleSocketWithoutApplicationWrites() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		h.connection.takeRefresh();
		for (int i = 1; i <= 5; i++) {
			h.now.set(i * 25_000L);
			socket.listener.onPing(socket, ByteBuffer.wrap(new byte[]{1}));
			h.connection.tick("account-a");
			assertTrue(h.connection.connected());
		}
		assertEquals(0, socket.pongs, "JDK automatically sends the protocol Pong; the listener must not duplicate it");
		assertEquals(0, socket.pings);
		assertEquals(0, socket.textWrites);
		assertEquals(1, h.attempts.size(), "backend Pings keep one idle connection alive");
		h.now.addAndGet(130_000L);
		h.connection.tick("account-a");
		assertFalse(h.connection.connected());
		assertTrue(socket.aborted);
		assertEquals(0, h.connection.takeRefresh(), "staleness may reconnect but never enables HTTP polling");
	}

	@Test
	void malformedMessagesFailClosedWithoutRequestingHttpFallback() {
		// Unknown or untyped frames are skipped (see anUnknownFrameIsSkipped...); only data that
		// cannot be read as a frame closes the connection.
		for (String invalid : List.of("not json", "[1,2")) {
			Harness h = new Harness();
			h.connection.tick("account-a");
			FakeSocket socket = h.open(0);
			socket.text("{\"type\":\"ready\"}", true);
			h.connection.takeRefresh();
			socket.text(invalid, true);
			assertTrue(socket.aborted);
			assertFalse(h.connection.connected());
			assertEquals(0, h.connection.takeRefresh());
		}
	}

	@Test void fullRosterAndFullReplacementFitAcrossFragments() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		var initial = fullRoster(1);
		String ready = "{\"type\":\"ready\",\"features\":[\"roster\"],\"roster\":{\"rev\":1,\"players\":" + initial + "}}";
		assertTrue(ready.length() > 8_192);
		socket.text(ready.substring(0, 5_000), false);
		socket.text(ready.substring(5_000), true);
		assertEquals(200, h.connection.rosterPlayers("account-a").orElseThrow().size());
		h.connection.takeRefresh();

		var removed = new com.google.gson.JsonArray();
		for (var entry : initial) removed.add(entry.getAsJsonObject().get("u"));
		String delta = "{\"type\":\"roster\",\"rev\":2,\"removed\":" + removed + ",\"added\":" + fullRoster(201) + "}";
		socket.text(delta.substring(0, 5_000), false);
		socket.text(delta.substring(5_000), true);
		var players = h.connection.rosterPlayers("account-a").orElseThrow();
		assertEquals(200, players.size());
		assertEquals("LongPlayer201", players.get(0).username());
		assertEquals(SharingLiveConnection.WORLD_PRESENCE, h.connection.takeRefresh());
		assertFalse(socket.aborted);
	}

	@Test void oversizedMessageIsRejectedBeforeItsLastFragment() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		h.connection.takeRefresh();

		socket.text("x".repeat(32_768), false);
		assertFalse(socket.aborted);
		socket.text("x", false);
		assertTrue(socket.aborted);
		assertFalse(h.connection.connected());
		assertEquals(0, h.connection.takeRefresh());
	}

	private static com.google.gson.JsonArray fullRoster(int first) {
		var roster = new com.google.gson.JsonArray();
		for (int i = first; i < first + 200; i++) {
			var player = new com.google.gson.JsonObject();
			player.addProperty("u", Long.MAX_VALUE - i);
			player.addProperty("n", "LongPlayer" + i);
			player.addProperty("id", "%032x".formatted(i));
			player.addProperty("p", true);
			roster.add(player);
		}
		return roster;
	}

	@Test void presenceRevisionIsIndependentAndComparedByEquality() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\",\"rev\":5,\"party\":7,\"folders\":9,\"client\":3,\"presence\":20}", true);
		assertEquals(initialRefresh(), h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"kind\":\"presence\",\"rev\":20}", true);
		assertEquals(0, h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"kind\":\"presence\",\"rev\":19}", true);
		assertEquals(SharingLiveConnection.PRESENCE, h.connection.takeRefresh(), "presence signatures need not increase");
		socket.text("{\"type\":\"changed\",\"kind\":\"presence\",\"rev\":19}", true);
		assertEquals(0, h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"kind\":\"party\",\"rev\":7}", true);
		socket.text("{\"type\":\"changed\",\"kind\":\"folders\",\"rev\":9}", true);
		socket.text("{\"type\":\"changed\",\"kind\":\"client\",\"rev\":3}", true);
		assertEquals(0, h.connection.takeRefresh(), "presence does not move another channel's revision");
	}

	@Test void reconnectRepairsOnlyAMissedPresenceChange() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket first = h.open(0);
		first.text("{\"type\":\"ready\",\"rev\":4,\"party\":4,\"folders\":4,\"client\":4,\"presence\":12}", true);
		h.connection.takeRefresh();
		first.listener.onClose(first, 1000, "");
		assertEquals(0, h.connection.takeRefresh());
		h.now.set(6_000L);
		h.connection.tick("account-a");
		FakeSocket second = h.open(1);
		second.text("{\"type\":\"ready\",\"rev\":4,\"party\":4,\"folders\":4,\"client\":4,\"presence\":11}", true);
		assertEquals(SharingLiveConnection.OPENED | SharingLiveConnection.PRESENCE, h.connection.takeRefresh());
	}

	@Test void unavailableBackendIsRetriedSlowlyAfterTheBudgetWithoutEnablingDataPolling() {
		Harness h = new Harness();
		for (int attempt = 0; attempt < SharingLiveConnection.MAX_CONNECT_ATTEMPTS; attempt++) {
			h.connection.tick("account-a");
			assertEquals(attempt + 1, h.attempts.size());
			h.attempts.get(attempt).future.completeExceptionally(new IllegalStateException("offline"));
			assertEquals(0, h.connection.takeRefresh());
			h.now.addAndGet(301_000L);
		}
		// Past the budget the client keeps trying, at most once per slow interval,
		// so a backend that recovers is found without a relaunch and one that does
		// not is barely touched.
		int spent = h.attempts.size();
		for (int tick = 0; tick < 50; tick++) {
			h.connection.tick("account-a");
			h.connection.tick("account-a");
			assertEquals(spent + tick + 1, h.attempts.size());
			h.attempts.get(h.attempts.size() - 1).future.completeExceptionally(new IllegalStateException("offline"));
			assertEquals(0, h.connection.takeRefresh());
			h.now.addAndGet(100_000L);
			h.connection.tick("account-a");
			assertEquals(spent + tick + 1, h.attempts.size(), "retried before the slow interval");
			h.now.addAndGet(201_000L);
		}
	}

	@Test void aRefusalIsRetriedNoSoonerThanItsRetryAfter() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		h.attempts.get(0).future.completeExceptionally(new java.util.concurrent.CompletionException(
			new java.net.http.WebSocketHandshakeException(new RefusedResponse(429, "40"))));
		h.now.set(39_999L);
		h.connection.tick("account-a");
		assertEquals(1, h.attempts.size(), "reconnected inside the Retry-After");
		h.now.set(40_000L);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size());
	}

	@Test void singleLeavesSpreadUniformlyOverOneToSixSecondsAtEveryPace() {
		for (int pace : new int[]{5_000, 20_000, 60_000}) {
			for (long sample : new long[]{0, 250, 500, 750, 999}) {
				Harness h = new Harness();
				h.jitter.set(sample);
				h.connection.tick("account-a");
				FakeSocket socket = h.open(0);
				socket.text("{\"type\":\"ready\",\"pace\":{\"reconnect_ms\":" + pace + "}}", true);
				h.connection.leaveWorld();
				assertTrue(socket.aborted);
				assertEquals(pace, h.connection.pace().reconnectMillis());
				long due = 1_000L + sample * 5L;
				h.now.set(due - 1);
				h.connection.tick("account-a");
				assertEquals(1, h.attempts.size(), "pace " + pace + ", jitter " + sample);
				h.now.set(due);
				h.connection.tick("account-a");
				assertEquals(2, h.attempts.size(), "pace " + pace + ", jitter " + sample);
			}
		}
	}

	@Test void leavingAnOpeningConnectionWithNoFailuresUsesTheLeaveDelay() {
		Harness h = new Harness();
		h.jitter.set(999);
		h.connection.tick("account-a");
		h.connection.leaveWorld();
		assertTrue(h.open(0).aborted);
		h.now.set(6_000);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size(), "an intentional leave has no failure backoff");
	}

	@Test void aSupersededRefusalCountsAsAFailureAndStillHonoursRetryAfter() {
		Harness h = new Harness();
		List<Boolean> recovered = new ArrayList<>();
		SharingLiveConnection.noticeSink(new SharingLiveConnection.NoticeSink() {
			@Override public void connected(boolean wasRecovered) { recovered.add(wasRecovered); }
			@Override public void dropped() { }
			@Override public void exhausted() { }
		});
		try {
			h.connection.tick("account-a");
			h.connection.leaveWorld();
			h.refuseFirst();
			h.now.set(39_999);
			h.connection.tick("account-a");
			assertEquals(1, h.attempts.size(), "a leave must preserve the refusal's Retry-After");
			h.now.set(40_000);
			h.connection.tick("account-a");
			h.open(1).text("{\"type\":\"ready\"}", true);
			assertEquals(List.of(true), recovered, "the refusal must count as an outage before recovery");
		} finally {
			SharingLiveConnection.noticeSink(null);
		}
	}

	@Test void aRefusalWhileTheLaunchGateIsClosedDoesNotCount() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		h.gateOpen = false;
		h.connection.tick("account-a");
		h.refuseFirst();
		h.gateOpen = true;
		h.now.set(5_000);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size(), "only the suspension delay applies after reopening");
	}

	@Test void paceFramesSetHowSoonTheClientReconnectsAndPublishes() {
		Harness h = new Harness();
		assertEquals(SharingStreamPace.DEFAULT, h.connection.pace());
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\",\"v\":3,\"pace\":{\"level\":1,\"presence_ms\":15000,\"read_ms\":8000,\"reconnect_ms\":20000}}", true);
		assertEquals(new SharingStreamPace(15_000L, 8_000L, 20_000L), h.connection.pace());
		socket.text("{\"type\":\"pace\",\"pace\":{\"level\":2,\"presence_ms\":45000,\"read_ms\":20000,\"reconnect_ms\":60000}}", true);
		assertEquals(new SharingStreamPace(45_000L, 20_000L, 60_000L), h.connection.pace());
		assertTrue(h.connection.connected(), "a pace frame is not an unexpected event");
		// A drop now waits at least the asked-for reconnect pace.
		socket.listener.onError(socket, new IllegalStateException("gone"));
		h.now.set(59_999L);
		h.connection.tick("account-a");
		assertEquals(1, h.attempts.size());
		h.now.set(60_000L);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size());
		// A new account does not inherit the previous account's pace.
		h.connection.reset();
		assertEquals(SharingStreamPace.DEFAULT, h.connection.pace());
	}

	@Test void nothingIsOpenedWhileTheLaunchCheckIsClosed() {
		AtomicLong now = new AtomicLong();
		List<Object> attempts = new ArrayList<>();
		boolean[] open = {false};
		SharingLiveConnection connection = new SharingLiveConnection((token, listener) -> {
			attempts.add(listener);
			return new CompletableFuture<>();
		}, now::get, () -> 0L, () -> open[0]);
		for (int i = 0; i < 20; i++) {
			now.addAndGet(60_000L);
			connection.tick("account-a");
		}
		assertTrue(attempts.isEmpty(), "connected before the release was cleared");
		open[0] = true;
		connection.tick("account-a");
		assertEquals(1, attempts.size());
	}

	@Test void scopedWorldEventsAndReconnectDoNotRequestPartyRosterRefresh() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket first = h.open(0);
		first.text("{\"type\":\"ready\",\"presence\":10,\"presence_network\":20,\"presence_world\":30}", true);
		assertEquals(initialRefresh(), h.connection.takeRefresh());
		first.text("{\"type\":\"changed\",\"kind\":\"presence\",\"rev\":11,\"presence_network\":20,\"presence_world\":31}", true);
		assertEquals(SharingLiveConnection.WORLD_PRESENCE, h.connection.takeRefresh());
		first.listener.onClose(first, 1000, "");
		h.now.set(6_000L);
		h.connection.tick("account-a");
		FakeSocket second = h.open(1);
		second.text("{\"type\":\"ready\",\"presence\":12,\"presence_network\":20,\"presence_world\":32}", true);
		assertEquals(SharingLiveConnection.OPENED | SharingLiveConnection.WORLD_PRESENCE, h.connection.takeRefresh());
		second.text("{\"type\":\"changed\",\"kind\":\"presence\",\"rev\":13,\"presence_network\":21,\"presence_world\":32}", true);
		assertEquals(SharingLiveConnection.PRESENCE, h.connection.takeRefresh());
		second.text("{\"type\":\"changed\",\"kind\":\"presence\",\"rev\":14}", true);
		assertEquals(SharingLiveConnection.PRESENCE, h.connection.takeRefresh(), "rolling older backend retains legacy roster refresh");
	}

	private static int initialRefresh() {
		return SharingLiveConnection.ALL | SharingLiveConnection.CLIENT | SharingLiveConnection.PRESENCE | SharingLiveConnection.OPENED;
	}

	private record RefusedResponse(int statusCode, String retryAfter) implements java.net.http.HttpResponse<Void> {
		@Override public java.net.http.HttpRequest request() { return null; }
		@Override public java.util.Optional<java.net.http.HttpResponse<Void>> previousResponse() { return java.util.Optional.empty(); }
		@Override public java.net.http.HttpHeaders headers() {
			return java.net.http.HttpHeaders.of(java.util.Map.of("Retry-After", List.of(retryAfter)), (a, b) -> true);
		}
		@Override public Void body() { return null; }
		@Override public java.util.Optional<javax.net.ssl.SSLSession> sslSession() { return java.util.Optional.empty(); }
		@Override public java.net.URI uri() { return java.net.URI.create("wss://backend.example/api/v3/stream"); }
		@Override public java.net.http.HttpClient.Version version() { return java.net.http.HttpClient.Version.HTTP_1_1; }
	}

	private static final class Harness {
		final AtomicLong now = new AtomicLong();
		final AtomicLong jitter = new AtomicLong();
		boolean gateOpen = true;
		final List<Attempt> attempts = new ArrayList<>();
		final SharingLiveConnection connection = new SharingLiveConnection((token, listener) -> {
			Attempt attempt = new Attempt(listener, new CompletableFuture<>());
			attempts.add(attempt);
			return attempt.future;
		}, now::get, jitter::get, () -> gateOpen);

		void refuseFirst() {
			attempts.get(0).future.completeExceptionally(new java.util.concurrent.CompletionException(
				new java.net.http.WebSocketHandshakeException(new RefusedResponse(429, "40"))));
		}

		FakeSocket open(int index) {
			Attempt attempt = attempts.get(index);
			FakeSocket socket = new FakeSocket(attempt.listener);
			attempt.listener.onOpen(socket);
			attempt.future.complete(socket);
			return socket;
		}
	}

	private record Attempt(WebSocket.Listener listener, CompletableFuture<WebSocket> future) { }

	private static final class FakeSocket implements WebSocket {
		final Listener listener;
		boolean aborted;
		int pongs;
		int pings;
		int textWrites;
		final List<String> sent = new ArrayList<>();
		FakeSocket(Listener listener) { this.listener = listener; }
		void text(String value, boolean last) { listener.onText(this, value, last); }
		@Override public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) { textWrites++; sent.add(data.toString()); return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPing(ByteBuffer message) { pings++; return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPong(ByteBuffer message) { pongs++; return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendClose(int statusCode, String reason) { return CompletableFuture.completedFuture(this); }
		@Override public void request(long n) { }
		@Override public String getSubprotocol() { return ""; }
		@Override public boolean isOutputClosed() { return aborted; }
		@Override public boolean isInputClosed() { return aborted; }
		@Override public void abort() { aborted = true; }
	}

	@org.junit.jupiter.api.AfterEach void resetSharedPace() { SharingStreamPace.reset(); }

	/**
	 * The backend can add a frame type without a new client. An unknown one must be
	 * skipped, because dropping the socket would disconnect every player on the
	 * release at the moment the backend starts using it.
	 */
	@Test void anUnknownFrameIsSkippedAndTheConnectionStaysUp() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\",\"rev\":1}", true);
		h.connection.takeRefresh();
		socket.text("{\"type\":\"something_new\",\"payload\":{\"a\":[1,2,3]}}", true);
		socket.text("{\"nothing\":\"typed\"}", true);
		socket.text("{\"type\":7}", true);
		assertTrue(h.connection.connected(), "an unknown frame dropped the connection");
		socket.text("{\"type\":\"changed\",\"kind\":\"party\",\"rev\":2,\"future_field\":true}", true);
		assertEquals(SharingLiveConnection.PARTY, h.connection.takeRefresh(), "frames after the unknown one are still read");
	}

	@Test void aFrameThatIsNotJsonStillClosesTheConnection() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		socket.text("this is not json", true);
		assertFalse(h.connection.connected());
	}

	@Test void aRetryFrameClosesAndWaitsAtLeastAsLongAsAsked() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		socket.text("{\"type\":\"retry\",\"after_ms\":45000}", true);
		assertFalse(h.connection.connected());
		h.now.set(44_999L);
		h.connection.tick("account-a");
		assertEquals(1, h.attempts.size());
		h.now.set(45_000L);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size());
	}

	@Test void aRetryAskIsBoundedBothWays() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		socket.text("{\"type\":\"retry\",\"after_ms\":99999999999}", true);
		h.now.set(600_000L);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size(), "an absurd ask kept the client away for more than ten minutes");
	}

	@Test void aDroppedFleetIsSpreadAcrossAWindowNotReleasedTogether() {
		long[] retryAt = new long[2];
		long[] jitterValues = {0L, 999L};
		for (int i = 0; i < 2; i++) {
			AtomicLong now = new AtomicLong();
			List<Object> attempts = new ArrayList<>();
			long jitter = jitterValues[i];
			SharingLiveConnection connection = new SharingLiveConnection((token, listener) -> {
				attempts.add(listener);
				return new CompletableFuture<>();
			}, now::get, () -> jitter);
			connection.tick("account-a");
			assertEquals(1, attempts.size());
			var listener = (java.net.http.WebSocket.Listener) attempts.get(0);
			FakeSocket socket = new FakeSocket(listener);
			listener.onOpen(socket);
			listener.onText(socket, "{\"type\":\"ready\"}", true);
			listener.onError(socket, new IllegalStateException("gone"));
			long step = 0;
			while (attempts.size() < 2 && step < 60_000L) { step += 100; now.set(step); connection.tick("account-a"); }
			retryAt[i] = step;
		}
		assertTrue(retryAt[1] >= retryAt[0] * 2.5, "the widest jitter returned at " + retryAt[1] + "ms vs " + retryAt[0] + "ms");
	}
}
