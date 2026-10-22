package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The connection budget and the notices it produces.
 *
 * Driven through the NoticeSink seam rather than the toast, so this runs without
 * a window, a font or a Minecraft instance.
 */
class SharingConnectionNoticeTest {
	private final List<String> notices = new ArrayList<>();

	@AfterEach void restoreDefaultSink() { SharingLiveConnection.noticeSink(null); }

	private SharingLiveConnection.NoticeSink recorder() {
		return new SharingLiveConnection.NoticeSink() {
			@Override public void connected(boolean recovered) { notices.add(recovered ? "reconnected" : "connected"); }
			@Override public void dropped() { notices.add("dropped"); }
			@Override public void exhausted() { notices.add("exhausted"); }
		};
	}

	@Test void anInitialSuccessfulHandshakeStaysQuiet() {
		Harness h = new Harness(recorder());
		h.connection.tick("account-a");
		h.open(0).text("{\"type\":\"ready\"}", true);
		assertEquals(List.of(), notices);
		assertTrue(h.connection.connected());
	}

	@Test void failingToConnectStaysQuietUntilTheBudgetIsSpent() {
		Harness h = new Harness(recorder());
		// Nine failures must produce nothing: a notice on every attempt would put
		// the same message on screen nine times over several minutes.
		for (int i = 0; i < SharingLiveConnection.MAX_CONNECT_ATTEMPTS - 1; i++) {
			h.now.addAndGet(301_000L);
			h.connection.tick("account-a");
			h.failLatest();
		}
		assertEquals(List.of(), notices, "a failed attempt must not announce itself on its own");

		h.now.addAndGet(301_000L);
		h.connection.tick("account-a");
		h.failLatest();
		assertEquals(List.of("exhausted"), notices);
	}

	@Test void afterTheBudgetTheClientKeepsTryingButOnlyAtTheSlowInterval() {
		Harness h = new Harness(recorder());
		for (int i = 0; i < SharingLiveConnection.MAX_CONNECT_ATTEMPTS; i++) {
			h.now.addAndGet(301_000L);
			h.connection.tick("account-a");
			h.failLatest();
		}
		int spent = h.attempts.size();
		assertEquals(SharingLiveConnection.MAX_CONNECT_ATTEMPTS, spent);
		assertEquals(List.of("exhausted"), notices);
		// The notice says it is still trying, so it must be, but slowly.
		h.now.addAndGet(100_000L);
		h.connection.tick("account-a");
		assertEquals(spent, h.attempts.size(), "retried before the slow interval");
		h.now.addAndGet(201_000L);
		h.connection.tick("account-a");
		assertEquals(spent + 1, h.attempts.size());
		h.failLatest();
		assertEquals(List.of("exhausted"), notices, "the same loss must not be announced again");
	}

	@Test void changingAccountRecoversWithoutARelaunch() {
		Harness h = new Harness(recorder());
		for (int i = 0; i < SharingLiveConnection.MAX_CONNECT_ATTEMPTS; i++) {
			h.now.addAndGet(301_000L);
			h.connection.tick("account-a");
			h.failLatest();
		}
		int spent = h.attempts.size();
		h.now.addAndGet(301_000L);
		h.connection.tick("account-b");
		assertTrue(h.attempts.size() > spent, "a new account must be allowed to connect");
	}

	@Test void losingAWorkingConnectionIsAnnounced() {
		Harness h = new Harness(recorder());
		h.connection.tick("account-a");
		h.open(0).text("{\"type\":\"ready\"}", true);
		notices.clear();

		h.attempts.get(0).listener.onError(null, new RuntimeException("reset by peer"));
		assertEquals(List.of("dropped"), notices);
		assertFalse(h.connection.connected());
	}

	@Test void recoveringAfterFailuresSaysSoAndClearsTheBudget() {
		Harness h = new Harness(recorder());
		for (int i = 0; i < 3; i++) {
			h.now.addAndGet(301_000L);
			h.connection.tick("account-a");
			h.failLatest();
		}
		h.now.addAndGet(301_000L);
		h.connection.tick("account-a");
		h.open(h.attempts.size() - 1).text("{\"type\":\"ready\"}", true);
		assertEquals(List.of("reconnected"), notices);

		// The budget reset, so a later run of failures gets its own ten attempts.
		notices.clear();
		for (int i = 0; i < SharingLiveConnection.MAX_CONNECT_ATTEMPTS - 1; i++) {
			h.now.addAndGet(301_000L);
			h.connection.tick("account-a");
			h.failLatest();
		}
		assertEquals(List.of("dropped"), notices, "only the first loss of a live socket is announced");
	}

	private static final class Harness {
		final AtomicLong now = new AtomicLong();
		final List<Attempt> attempts = new ArrayList<>();
		final SharingLiveConnection connection;

		Harness(SharingLiveConnection.NoticeSink sink) {
			SharingLiveConnection.noticeSink(sink);
			connection = new SharingLiveConnection((token, listener) -> {
				Attempt attempt = new Attempt(listener, new CompletableFuture<>());
				attempts.add(attempt);
				return attempt.future;
			}, now::get, () -> 0L);
		}

		FakeSocket open(int index) {
			Attempt attempt = attempts.get(index);
			FakeSocket socket = new FakeSocket(attempt.listener);
			attempt.listener.onOpen(socket);
			attempt.future.complete(socket);
			return socket;
		}

		void failLatest() {
			attempts.get(attempts.size() - 1).future.completeExceptionally(new RuntimeException("refused"));
		}
	}

	private record Attempt(WebSocket.Listener listener, CompletableFuture<WebSocket> future) { }

	private static final class FakeSocket implements WebSocket {
		final Listener listener;
		FakeSocket(Listener listener) { this.listener = listener; }
		void text(String value, boolean last) { listener.onText(this, value, last); }
		@Override public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPing(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPong(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendClose(int statusCode, String reason) { return CompletableFuture.completedFuture(this); }
		@Override public void request(long n) { }
		@Override public String getSubprotocol() { return ""; }
		@Override public boolean isOutputClosed() { return false; }
		@Override public boolean isInputClosed() { return false; }
		@Override public void abort() { }
	}
}
