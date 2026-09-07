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
	@Test
	void waypointEditsRefreshOnlyTheChangedKindOfFolder() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		assertEquals(SharingLiveConnection.ALL, h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"scope\":\"party\"}", true);
		assertEquals(SharingLiveConnection.PARTY, h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"scope\":\"folders\"}", true);
		assertEquals(SharingLiveConnection.FOLDERS, h.connection.takeRefresh());
		socket.text("{\"type\":\"changed\",\"scope\":\"party\"}", true);
		socket.text("{\"type\":\"changed\",\"scope\":\"folders\"}", true);
		assertEquals(SharingLiveConnection.PARTY | SharingLiveConnection.FOLDERS, h.connection.takeRefresh());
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
	void connectionLossRestoresPollingAndBacksOffFailedAttempts() {
		Harness h = new Harness();
		h.connection.tick("account-a");
		FakeSocket socket = h.open(0);
		socket.text("{\"type\":\"ready\"}", true);
		h.connection.takeRefresh();
		socket.listener.onError(socket, new IllegalStateException("disconnected"));
		assertFalse(h.connection.connected());
		assertTrue(h.connection.takeRefresh() != 0);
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
	void heartbeatKeepsIdleSocketAliveButSilentConnectionFallsBack() {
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
		assertEquals(5, socket.pongs);
		h.now.addAndGet(130_000L);
		h.connection.tick("account-a");
		assertFalse(h.connection.connected());
		assertTrue(socket.aborted);
		assertTrue(h.connection.takeRefresh() != 0);
	}

	@Test
	void malformedAndOversizedMessagesFailClosedWithoutStoppingRestPolling() {
		for (String invalid : List.of("not json", "{}", "{\"type\":\"waypoint_payload\"}", "x".repeat(1_025))) {
			Harness h = new Harness();
			h.connection.tick("account-a");
			FakeSocket socket = h.open(0);
			socket.text("{\"type\":\"ready\"}", true);
			h.connection.takeRefresh();
			socket.text(invalid, true);
			assertTrue(socket.aborted);
			assertFalse(h.connection.connected());
			assertTrue(h.connection.takeRefresh() != 0);
		}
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
		FakeSocket(Listener listener) { this.listener = listener; }
		void text(String value, boolean last) { listener.onText(this, value, last); }
		@Override public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPing(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPong(ByteBuffer message) { pongs++; return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendClose(int statusCode, String reason) { return CompletableFuture.completedFuture(this); }
		@Override public void request(long n) { }
		@Override public String getSubprotocol() { return ""; }
		@Override public boolean isOutputClosed() { return aborted; }
		@Override public boolean isInputClosed() { return aborted; }
		@Override public void abort() { aborted = true; }
	}
}
