package com.wwaypoints.client.sharing;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.*;

class SharingHttpTransportTest {
	@Test void aResponseFinishingAfterCutoffCannotReturnBackendData() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var allowed = new java.util.concurrent.atomic.AtomicBoolean(true);
		server.createContext("/sharing/party", exchange -> {
			allowed.set(false);
			byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(200, body.length);
			try (var output = exchange.getResponseBody()) { output.write(body); }
		});
		server.start();
		try {
			var transport = new SharingHttpTransport(base(server), new SharingRetryBackoff(() -> 0, () -> 0, () -> 0), allowed::get);
			assertThrows(CompletionException.class, () -> transport.request("account", "party", "GET", null).join());
		} finally { server.stop(0); }
	}

	@Test void transientWriteFailurePausesOtherRoutesAndNeverReplaysMutation() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var calls = new java.util.concurrent.atomic.AtomicInteger();
		server.createContext("/sharing/", exchange -> {
			calls.incrementAndGet();
			exchange.getRequestBody().readAllBytes();
			exchange.sendResponseHeaders(502, -1);
			exchange.close();
		});
		server.start();
		try {
			var clock = new java.util.concurrent.atomic.AtomicLong();
			var backoff = new SharingRetryBackoff(clock::get, () -> 0, () -> 0);
			var writer = new SharingHttpTransport(base(server), backoff);
			var reader = new SharingHttpTransport(base(server), backoff);
			assertThrows(CompletionException.class, () -> writer.request("a", "update", "POST", "{}").join());
			assertEquals(2_000, reader.retryAfterMillis("a"));
			assertThrows(CompletionException.class, () -> reader.request("a", "party", "GET", null).join());
			assertEquals(1, calls.get());
			clock.set(2_000);
			assertEquals(0, reader.retryAfterMillis("a"));
			assertEquals(1, calls.get());
		} finally { server.stop(0); }
	}

	@Test void refusedConnectionEstablishesSharedCooldown() throws Exception {
		URI endpoint;
		try (var reserved = new java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
			endpoint = URI.create("http://127.0.0.1:" + reserved.getLocalPort() + "/sharing/");
		}
		var backoff = new SharingRetryBackoff(() -> 0, () -> 0, () -> 0);
		var transport = new SharingHttpTransport(endpoint, backoff);
		assertThrows(CompletionException.class, () -> transport.request("a", "party", "GET", null).join());
		assertEquals(2_000, transport.retryAfterMillis("a"));
	}

	@Test
	void compressesLargerJsonAndKeepsSmallMessagesPlain() throws Exception {
		String large = "{\"name\":\"Café 雪\",\"waypoints\":\"" + "unchanged-style-fields,".repeat(500) + "\"}";
		var encoded = SharingHttpTransport.encode(large);
		assertTrue(encoded.compressed());
		assertTrue(encoded.bytes().length < large.getBytes(StandardCharsets.UTF_8).length / 5);
		assertEquals(large, SharingHttpTransport.decode(new ByteArrayInputStream(encoded.bytes()), "gzip", 100_000));
		assertFalse(SharingHttpTransport.encode("{\"revision\":2}").compressed());
		assertThrows(IOException.class, () -> SharingHttpTransport.decode(new ByteArrayInputStream(encoded.bytes()), "gzip", 100));
		assertThrows(IOException.class, () -> SharingHttpTransport.decode(new ByteArrayInputStream(new byte[]{1, 2}), "gzip", 100));
	}

	@Test
	void httpRoundTripHandlesCompressedRequestsAndResponses() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		String json = "{\"items\":\"" + "waypoint-style-and-position,".repeat(500) + "\"}";
		server.createContext("/sharing/update", exchange -> {
			assertEquals("gzip", exchange.getRequestHeaders().getFirst("Content-Encoding"));
			assertEquals("gzip", exchange.getRequestHeaders().getFirst("Accept-Encoding"));
			assertEquals(json, SharingHttpTransport.decode(exchange.getRequestBody(), "gzip", 1 << 20));
			byte[] response = SharingHttpTransport.encode(json).bytes();
			exchange.getResponseHeaders().set("Content-Encoding", "gzip");
			exchange.sendResponseHeaders(200, response.length);
			try (var output = exchange.getResponseBody()) { output.write(response); }
		});
		server.start();
		try {
			var transport = new SharingHttpTransport(base(server));
			var response = transport.request("account-a", "update", "POST", json).join();
			assertEquals(200, response.statusCode());
			assertEquals(json, response.body());
		} finally { server.stop(0); }
	}

	@Test
	void conditionalReadsAreIsolatedByAccountAndCompleteRequestPath() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		List<String> seenValidators = new ArrayList<>();
		server.createContext("/sharing/party", exchange -> {
			String condition = exchange.getRequestHeaders().getFirst("If-None-Match");
			seenValidators.add(condition == null ? "" : condition);
			String identity = exchange.getRequestHeaders().getFirst("Authorization") + exchange.getRequestURI();
			String etag = "W/\"" + identity.hashCode() + "\"";
			exchange.getResponseHeaders().set("ETag", etag);
			if (etag.equals(condition)) {
				exchange.sendResponseHeaders(304, -1);
				exchange.close();
			} else {
				byte[] response = identity.getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, response.length);
				try (var output = exchange.getResponseBody()) { output.write(response); }
			}
		});
		server.start();
		try {
			var transport = new SharingHttpTransport(base(server));
			var first = transport.request("a", "party?world=one", "GET", null).join();
			// The clock counts milliseconds, and two local requests can share one.
			while (System.currentTimeMillis() <= first.warpClock().startedAt()) Thread.sleep(1);
			var cached = transport.request("a", "party?world=one", "GET", null).join();
			assertEquals(first.body(), cached.body());
			assertEquals(first.statusCode(), cached.statusCode());
			assertTrue(cached.warpClock().serverTime() > 0);
			assertTrue(cached.warpClock().startedAt() > first.warpClock().startedAt());
			assertNotEquals(first, transport.request("a", "party?world=two", "GET", null).join());
			assertNotEquals(first, transport.request("b", "party?world=one", "GET", null).join());
			assertEquals("", seenValidators.get(0));
			assertFalse(seenValidators.get(1).isBlank());
			assertEquals("", seenValidators.get(2));
			assertEquals("", seenValidators.get(3));
		} finally { server.stop(0); }
	}

	@Test
	void refusesNotModifiedWithoutMatchingCachedResponse() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/sharing/party", exchange -> { exchange.sendResponseHeaders(304, -1); exchange.close(); });
		server.start();
		try {
			var transport = new SharingHttpTransport(base(server));
			assertThrows(CompletionException.class, () -> transport.request("a", "party", "GET", null).join());
		} finally { server.stop(0); }
	}

	@Test
	void notModifiedUsesFreshPresenceHeaderAndNeverReusesCachedProof() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var calls = new java.util.concurrent.atomic.AtomicInteger();
		server.createContext("/sharing/party", exchange -> {
			int call = calls.incrementAndGet();
			exchange.getResponseHeaders().set("ETag", "\"stable-folder\"");
			if (call < 3) exchange.getResponseHeaders().set("X-WWaypoints-Presence-Age",
				call == 1 ? "{\"Guest\":30000}" : "{\"Guest\":0}");
			if (call == 1) {
				byte[] body = "{\"party\":{}}".getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, body.length);
				try (var output = exchange.getResponseBody()) { output.write(body); }
			} else { exchange.sendResponseHeaders(304, -1); exchange.close(); }
		});
		server.start();
		try {
			var transport = new SharingHttpTransport(base(server));
			var first = transport.request("a", "party", "GET", null).join();
			var second = transport.request("a", "party", "GET", null).join();
			assertEquals(first.body(), second.body());
			assertTrue(second.presenceObservedAt().get("Guest") > first.presenceObservedAt().get("Guest"));
			var third = transport.request("a", "party", "GET", null).join();
			assertEquals(first.body(), third.body());
			assertTrue(third.presenceObservedAt().isEmpty());
		} finally { server.stop(0); }
	}

	private static URI base(HttpServer server) {
		return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/sharing/");
	}
}
