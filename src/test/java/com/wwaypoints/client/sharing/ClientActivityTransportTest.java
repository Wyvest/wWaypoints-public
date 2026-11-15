package com.wwaypoints.client.sharing;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ClientActivityTransportTest {
	@AfterEach void restoreGate() { SharingLaunchGate.SHARED.assumeSupported(); }

	@Test void activityAndSharingHonorTheSameAccountCooldownWithoutReplay() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var calls = new AtomicInteger();
		server.createContext("/api/v3/client/activity", exchange -> {
			calls.incrementAndGet();
			exchange.getResponseHeaders().set("Retry-After", "3600");
			exchange.sendResponseHeaders(429, -1);
			exchange.close();
		});
		server.start();
		try {
			var clock = new AtomicLong();
			var backoff = new SharingRetryBackoff(clock::get, () -> 0L, () -> 0.0);
			var transport = new SharingHttpTransport(base(server), backoff);
			var failure = assertThrows(CompletionException.class,
				() -> transport.registerActivity("account", "0.9.0", "1.21.11", "fabric", true).join());
			assertEquals(3_600_000, SharingRetryBackoff.retryAfterMillis(failure));
			assertThrows(CompletionException.class, () -> transport.request("account", "party", "GET", null).join());
			assertThrows(CompletionException.class,
				() -> transport.registerActivity("account", "0.9.0", "1.21.11", "fabric", true).join());
			assertEquals(1, calls.get());
			clock.set(3_600_000);
			assertEquals(1, calls.get(), "cooldown expiry must not replay a request");
		} finally { server.stop(0); }
	}

	@Test void anExistingSharingCooldownPreventsActivityFromReachingTheWire() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var calls = new AtomicInteger();
		server.createContext("/", exchange -> { calls.incrementAndGet(); exchange.sendResponseHeaders(204, -1); exchange.close(); });
		server.start();
		try {
			var backoff = new SharingRetryBackoff(() -> 0L, () -> 0L, () -> 0.0);
			var base = base(server);
			assertThrows(SharingApiClient.SharingApiException.class,
				() -> backoff.response(backoff.begin(base + "\u0000account"), 503, "120"));
			var transport = new SharingHttpTransport(base, backoff);
			assertThrows(CompletionException.class,
				() -> transport.registerActivity("account", "0.9.0", "1.21.11", "fabric", false).join());
			assertEquals(0, calls.get());
		} finally { server.stop(0); }
	}

	@Test void activityRetirementLatchesTheGateWithTheExplicitServiceBlockReason() throws Exception {
		SharingLaunchGate.SHARED.assumeSupported();
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var calls = new AtomicInteger();
		server.createContext("/api/v3/client/activity", exchange -> {
			calls.incrementAndGet();
			byte[] body = "{\"blocked\":true,\"update_available\":false,\"reason\":\"service_unavailable\"}".getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(426, body.length);
			try (var output = exchange.getResponseBody()) { output.write(body); }
		});
		server.start();
		try {
			var transport = SharingHttpTransport.production(base(server));
			assertThrows(CompletionException.class,
				() -> transport.registerActivity("activity-cutoff", "0.9.0", "1.21.11", "fabric", false).join());
			assertTrue(SharingAvailability.blocked());
			assertFalse(SharingAvailability.updateAvailable());
			assertThrows(CompletionException.class, () -> transport.request("activity-cutoff", "party", "GET", null).join());
			assertEquals(1, calls.get());
		} finally { server.stop(0); }
	}

	private static URI base(HttpServer server) {
		return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/v3/sharing/");
	}
}
