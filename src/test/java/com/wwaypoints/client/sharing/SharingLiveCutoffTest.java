package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class SharingLiveCutoffTest {
	@AfterEach void restoreNotices() { SharingLiveConnection.noticeSink(null); SharingStreamPace.reset(); }

	@Test void anExternalCutoffAbortsTheOpenSocketAndDiscardsLateSignalsSilently() {
		var fixture = new Fixture();
		var socket = fixture.open();
		socket.text("{\"type\":\"ready\"}");
		fixture.connection.takeRefresh();
		fixture.allowed.set(false);
		socket.text("{\"type\":\"changed\",\"kind\":\"client\",\"rev\":99}");
		assertTrue(socket.aborted);
		assertFalse(fixture.connection.connected());
		assertEquals(0, fixture.connection.takeRefresh());
		fixture.connection.tick("account");
		assertEquals(1, fixture.attempts.size());
		assertEquals(0, fixture.notices);
	}

	@Test void aDeprecatedFramePermanentlyRetiresTheSocketWithoutDisconnectNotices() {
		var fixture = new Fixture();
		int[] retired = {0};
		fixture.connection.onRetired(() -> retired[0]++);
		var socket = fixture.open();
		socket.text("{\"type\":\"ready\"}");
		socket.text("{\"type\":\"deprecated\"}");
		assertEquals(1, retired[0]);
		assertTrue(socket.aborted);
		assertFalse(fixture.connection.connected());
		fixture.connection.reset();
		fixture.connection.tick("another-account");
		assertEquals(1, fixture.attempts.size(), "account or world resets must not revive a retired release");
		assertEquals(0, fixture.connection.takeRefresh());
		assertEquals(0, fixture.notices);
	}

	@Test void aHandshakeCompletingAfterCutoffCannotInstallASocket() {
		var fixture = new Fixture();
		fixture.connection.tick("account");
		fixture.allowed.set(false);
		var socket = new Socket(fixture.attempts.get(0));
		socket.listener.onOpen(socket);
		fixture.opening.complete(socket);
		assertTrue(socket.aborted);
		assertFalse(fixture.connection.connected());
		assertEquals(0, fixture.notices);
	}

	@Test void aLiveBlockCarriesItsServiceUnavailableReason() {
		var fixture = new Fixture();
		var reason = new java.util.concurrent.atomic.AtomicReference<SharingBlockReason>();
		fixture.connection.onBlocked(reason::set);
		var socket = fixture.open();
		socket.text("{\"type\":\"ready\"}");
		socket.text("{\"type\":\"deprecated\",\"blocked\":true,\"update_available\":false,\"reason\":\"service_unavailable\"}");
		assertEquals(SharingBlockReason.SERVICE_UNAVAILABLE, reason.get());
		assertTrue(socket.aborted);
		assertEquals(0, fixture.notices);
	}

	@Test void aCloseWithoutTheFrameStillPreservesTheServiceUnavailableReason() {
		var fixture = new Fixture();
		var reason = new java.util.concurrent.atomic.AtomicReference<SharingBlockReason>();
		fixture.connection.onBlocked(reason::set);
		var socket = fixture.open();
		socket.text("{\"type\":\"ready\"}");
		socket.listener.onClose(socket, 4426, "service_unavailable");
		assertEquals(SharingBlockReason.SERVICE_UNAVAILABLE, reason.get());
		assertFalse(fixture.connection.connected());
		assertEquals(0, fixture.notices);
	}

	private static final class Fixture {
		final AtomicBoolean allowed = new AtomicBoolean(true);
		final List<WebSocket.Listener> attempts = new ArrayList<>();
		final CompletableFuture<WebSocket> opening = new CompletableFuture<>();
		final SharingLiveConnection connection = new SharingLiveConnection((token, listener) -> {
			attempts.add(listener);
			return opening;
		}, () -> 0L, () -> 0L, allowed::get);
		int notices;

		Fixture() {
			SharingLiveConnection.noticeSink(new SharingLiveConnection.NoticeSink() {
				public void connected(boolean recovered) { notices++; }
				public void dropped() { notices++; }
				public void exhausted() { notices++; }
			});
		}

		Socket open() {
			connection.tick("account");
			var socket = new Socket(attempts.get(0));
			socket.listener.onOpen(socket);
			opening.complete(socket);
			return socket;
		}
	}

	private static final class Socket implements WebSocket {
		final Listener listener;
		boolean aborted;
		Socket(Listener listener) { this.listener = listener; }
		void text(String text) { listener.onText(this, text, true); }
		public CompletableFuture<WebSocket> sendText(CharSequence text, boolean last) { return CompletableFuture.completedFuture(this); }
		public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
		public CompletableFuture<WebSocket> sendPing(ByteBuffer data) { return CompletableFuture.completedFuture(this); }
		public CompletableFuture<WebSocket> sendPong(ByteBuffer data) { return CompletableFuture.completedFuture(this); }
		public CompletableFuture<WebSocket> sendClose(int code, String reason) { return CompletableFuture.completedFuture(this); }
		public void request(long count) { }
		public String getSubprotocol() { return ""; }
		public boolean isOutputClosed() { return aborted; }
		public boolean isInputClosed() { return aborted; }
		public void abort() { aborted = true; }
	}
}
