package com.wwaypoints.client.sharing;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Map;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class SharingBackpressureTransportTest {
	@Test
	void sharedCooldownBlocksBackgroundWorkButDeliberateActionsReachServerWithoutAutomaticReplay() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var calls = new AtomicInteger();
		server.createContext("/sharing/", exchange -> {
			int call = calls.incrementAndGet();
			exchange.getResponseHeaders().set("Retry-After", "9");
			exchange.sendResponseHeaders(call == 1 ? 429 : 204, -1);
			exchange.close();
		});
		server.start();
		try {
			var clock = new AtomicLong();
			var gate = new SharingRetryBackoff(clock::get, () -> 0, () -> 0);
			var base = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/sharing/");
			var first = new SharingHttpTransport(base, gate);
			var second = new SharingHttpTransport(base, gate);
			var failure = assertThrows(CompletionException.class, () -> first.request("account", "one-time", "POST", "{}").join());
			assertTrue(SharingRetryBackoff.isThrottled(failure));
			assertEquals(9_000, SharingRetryBackoff.retryAfterMillis(failure));
			for (var route : Map.of("players?scope=network", "GET", "presence", "POST", "party", "GET", "folders/folder", "PUT",
				"client/activity", "POST", "one-time", "POST", "one-time/quote", "POST", "offers", "GET").entrySet()) {
				var rejected = assertThrows(CompletionException.class, () -> second.request("account", route.getKey(), route.getValue(), null).join());
				assertTrue(SharingRetryBackoff.isThrottled(rejected), route.getKey());
				assertTrue(((SharingApiClient.SharingApiException) rejected.getCause()).locallyDeferred(), route.getKey());
			}
			assertEquals(1, calls.get());
			for (String route : List.of("folders", "folders/invite", "party/power-free")) {
				assertEquals(204, second.request("account", route, "POST", "{}").join().statusCode(), route);
			}
			assertEquals(4, calls.get(), "Deliberate actions must pass both cooldown checks and reach the server");
			assertEquals(9_000, second.retryAfterMillis("account"), "Action success during cooldown must not resume background traffic");
			clock.addAndGet(9_000);
			assertEquals(4, calls.get(), "Expiry itself never submits a queued request");
			assertEquals(204, second.request("account", "presence/disconnect", "POST", "{}").join().statusCode());
			assertEquals(5, calls.get());
		} finally { server.stop(0); }
	}

	@Test
	void deliberateActionsStillPropagateServer429And503WithoutReplayWhileReadsStayBlocked() throws Exception {
		for (int status : new int[]{429, 503}) {
			var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			var calls = new AtomicInteger();
			server.createContext("/sharing/", exchange -> {
				calls.incrementAndGet();
				exchange.getResponseHeaders().set("Retry-After", "5");
				exchange.sendResponseHeaders(status, -1);
				exchange.close();
			});
			server.start();
			try {
				var clock = new AtomicLong();
				var gate = new SharingRetryBackoff(clock::get, () -> 0, () -> 0);
				var api = new SharingApiClient(new SharingHttpTransport(
					URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/sharing/"), gate));
				var context = new SharingWorldContext("server", "world", "dimension", "instance", List.of("Player"));
				var error = assertThrows(CompletionException.class, () -> api.presence("a", context).join());
				assertEquals(status, ((SharingApiClient.SharingApiException) error.getCause()).statusCode());
				assertTrue(SharingRetryBackoff.isThrottled(error));
				assertThrows(CompletionException.class, () -> api.players("a", context).join());
				var inviteError = assertThrows(CompletionException.class, () -> api.invite("a", context, "folder", "Guest").join());
				var refusal = (SharingApiClient.SharingApiException) inviteError.getCause();
				assertEquals(status, refusal.statusCode());
				assertFalse(refusal.locallyDeferred(), "The server must decide whether to refuse deliberate actions");
				assertTrue(SharingRetryBackoff.isThrottled(inviteError));
				assertThrows(CompletionException.class, () -> api.party("a", context).join());
				assertEquals(2, calls.get());
				clock.addAndGet(60_000);
				assertEquals(2, calls.get(), "A refused action is not queued for automatic replay");
			} finally { server.stop(0); }
		}
	}

	@Test
	void deliberateActionIgnoringCooldownStillRejectsObsoleteContextCompletion() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var arrived = new CountDownLatch(1);
		var release = new CountDownLatch(1);
		var calls = new AtomicInteger();
		server.createContext("/sharing/", exchange -> {
			calls.incrementAndGet();
			arrived.countDown();
			try {
				if (!release.await(5, TimeUnit.SECONDS)) throw new java.io.IOException("Response release timed out");
				exchange.sendResponseHeaders(204, -1);
			} catch (InterruptedException error) {
				Thread.currentThread().interrupt();
				throw new java.io.IOException(error);
			} finally { exchange.close(); }
		});
		server.start();
		try {
			var gate = new SharingRetryBackoff(() -> 0, () -> 0, () -> 0);
			var base = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/sharing/");
			assertThrows(SharingApiClient.SharingApiException.class,
				() -> gate.response(gate.begin(base + "\u0000account"), 429, "9"));
			var request = new SharingHttpTransport(base, gate).request("account", "folders/invite", "POST", "{}");
			assertTrue(arrived.await(5, TimeUnit.SECONDS));
			gate.invalidateRequests();
			release.countDown();
			var error = assertThrows(CompletionException.class, () -> request.orTimeout(5, TimeUnit.SECONDS).join());
			assertInstanceOf(CancellationException.class, error.getCause());
			assertEquals(1, calls.get());
			assertEquals(9_000, gate.remaining(base + "\u0000account"));
		} finally {
			release.countDown();
			server.stop(0);
		}
	}
}
