package com.wwaypoints.client.sharing;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/** Refusals are when pace matters most, so the header must be read before they are thrown. */
class SharingHttpPaceTransportTest {
	@AfterEach void reset() { SharingHttpPace.reset(); SharingStreamPace.reset(); }

	@ParameterizedTest @ValueSource(ints = {200, 204, 304, 400, 401, 408, 426, 429, 500, 503})
	void paceIsObservedOnEveryAnswerIncludingRefusals(int status) throws Exception {
		request(status, new AtomicBoolean(true), false);
		var pace = SharingHttpPace.take(SharingStreamPace.DEFAULT);
		assertNotNull(pace, "ignored on " + status);
		assertEquals(60_000, pace.reconnectMillis());
	}

	@Test void aGateThatClosedDuringTheRequestDoesNotHideThePace() throws Exception {
		request(503, new AtomicBoolean(true), true);
		assertNotNull(SharingHttpPace.take(SharingStreamPace.DEFAULT));
	}

	@Test void aRefusedRequestSlowsTheNextStreamReconnect() throws Exception {
		request(429, new AtomicBoolean(true), false);
		var live = new SharingLiveConnection((token, listener) -> new CompletableFuture<>(), () -> 0L, () -> 0L);
		live.tick("a");
		assertEquals(60_000, live.pace().reconnectMillis());
	}

	private static void request(int status, AtomicBoolean open, boolean closeGate) throws Exception {
		SharingHttpPace.reset();
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/sharing/", exchange -> {
			if (closeGate) open.set(false);
			exchange.getResponseHeaders().set("X-WWaypoints-Pace", "{\"level\":2,\"presence_ms\":45000,\"reconnect_ms\":60000}");
			exchange.getResponseHeaders().set("Retry-After", "9");
			exchange.sendResponseHeaders(status, -1);
			exchange.close();
		});
		server.start();
		try {
			new SharingHttpTransport(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/sharing/"),
				new SharingRetryBackoff(() -> 0, () -> 0, () -> 0), open::get)
				.request("a", "presence", "POST", "{}").handle((response, error) -> null).join();
		} finally { server.stop(0); }
	}
}
