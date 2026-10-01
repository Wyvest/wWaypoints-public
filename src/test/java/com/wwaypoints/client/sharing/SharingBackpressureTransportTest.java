package com.wwaypoints.client.sharing;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Map;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class SharingBackpressureTransportTest {
	@Test
	void sharedCooldownBlocksReadsFolderUpdatesOneTimeQuotesAndSendsWithoutAutomaticReplay() throws Exception {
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
				"folders/folder/invite", "POST", "one-time", "POST", "one-time/quote", "POST", "offers", "GET", "party/power-free", "POST").entrySet()) {
				var rejected = assertThrows(CompletionException.class, () -> second.request("account", route.getKey(), route.getValue(), null).join());
				assertTrue(SharingRetryBackoff.isThrottled(rejected), route.getKey());
			}
			assertEquals(1, calls.get());
			clock.addAndGet(9_000);
			assertEquals(1, calls.get(), "Expiry itself never submits a queued request");
			assertEquals(204, second.request("account", "presence/disconnect", "POST", "{}").join().statusCode());
			assertEquals(2, calls.get());
		} finally { server.stop(0); }
	}

	@Test
	void presenceAndApiReadsNeverTurn429OrRetryAfter503IntoSuccess() throws Exception {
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
				assertThrows(CompletionException.class, () -> api.invite("a", context, "folder", "Guest").join());
				assertThrows(CompletionException.class, () -> api.party("a", context).join());
				assertEquals(1, calls.get());
			} finally { server.stop(0); }
		}
	}
}
