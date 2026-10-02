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
		h.now.set(1_000L);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size());
		h.attempts.get(1).future.completeExceptionally(new IllegalStateException("offline"));
		h.now.set(2_999L);
		h.connection.tick("account-a");
		assertEquals(2, h.attempts.size());
		h.now.set(3_000L);
		h.connection.tick("account-a");
		assertEquals(3, h.attempts.size());
	}

	@Test
	void lateHandshakeAndCallbacksCannotAttachPreviousAccount() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		h.connection.tick("account-b");
		FakeSocket old = h.open(0);
		assertTrue(old.aborted);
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
	void malformedAndOversizedMessagesFailClosedWithoutRequestingHttpFallback() {
		for (String invalid : List.of("not json", "{}", "{\"type\":\"waypoint_payload\"}", "x".repeat(8_193))) {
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
		h.now.set(1_000L);
		h.connection.tick("account-a");
		FakeSocket second = h.open(1);
		second.text("{\"type\":\"ready\",\"rev\":4,\"party\":4,\"folders\":4,\"client\":4,\"presence\":11}", true);
		assertEquals(SharingLiveConnection.OPENED | SharingLiveConnection.PRESENCE, h.connection.takeRefresh());
	}

	@Test void unavailableBackendExhaustsConnectionAttemptsWithoutEnablingDataPolling() {
		Harness h = new Harness();
		for (int attempt = 0; attempt < SharingLiveConnection.MAX_CONNECT_ATTEMPTS; attempt++) {
			h.connection.tick("account-a");
			assertEquals(attempt + 1, h.attempts.size());
			h.attempts.get(attempt).future.completeExceptionally(new IllegalStateException("offline"));
			assertEquals(0, h.connection.takeRefresh());
			h.now.addAndGet(120_000L);
		}
		for (int tick = 0; tick < 1_000; tick++) {
			h.now.addAndGet(120_000L);
			h.connection.tick("account-a");
			assertEquals(0, h.connection.takeRefresh());
		}
		assertEquals(SharingLiveConnection.MAX_CONNECT_ATTEMPTS, h.attempts.size());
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
		h.now.set(1_000L);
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

	private static final class Harness {
		final AtomicLong now = new AtomicLong();
		final List<Attempt> attempts = new ArrayList<>();
		final SharingLiveConnection connection = new SharingLiveConnection((token, listener) -> {
			Attempt attempt = new Attempt(listener, new CompletableFuture<>());
			attempts.add(attempt);
			return attempt.future;
		}, now::get, () -> 0L);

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
		FakeSocket(Listener listener) { this.listener = listener; }
		void text(String value, boolean last) { listener.onText(this, value, last); }
		@Override public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) { textWrites++; return CompletableFuture.completedFuture(this); }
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
}
