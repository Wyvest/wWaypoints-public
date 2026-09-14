package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharedFolderPagesTest {
	@Test void fetchesMoreThanTwoHundredFoldersThroughRealHttp() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		AtomicInteger requests = new AtomicInteger();
		server.createContext("/folders", exchange -> {
			String query = exchange.getRequestURI().getQuery();
			assertTrue(query.contains("paged=true"));
			assertTrue(query.contains("world_key=world"));
			assertEquals("Bearer test-account", exchange.getRequestHeaders().getFirst("Authorization"));
			int start = query.contains("cursor=200") ? 200 : query.contains("cursor=100") ? 100 : 0;
			byte[] body = page(start, start == 200 ? 25 : 100, start == 200 ? "" : "" + (start + 100)).toString().getBytes(StandardCharsets.UTF_8);
			requests.incrementAndGet();
			exchange.sendResponseHeaders(200, body.length);
			try (var output = exchange.getResponseBody()) { output.write(body); }
		});
		server.start();
		try {
			var api = new SharingApiClient(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"));
			var folders = api.folders("test-account", new SharingWorldContext("server", "world", "overworld", "instance", List.of())).join();
			assertEquals(225, folders.size());
			assertEquals("224", folders.get(224).folderId());
			assertEquals(3, requests.get());
		} finally { server.stop(0); }
	}

	@Test void laterPageFailureNeverReturnsAnAuthoritativePartialList() {
		AtomicInteger applications = new AtomicInteger();
		var loaded = new SharedFolderPages(cursor -> cursor.isEmpty() ? CompletableFuture.completedFuture(page(0, 100, "100"))
			: CompletableFuture.failedFuture(new IllegalStateException("offline"))).load();
		assertThrows(CompletionException.class, () -> loaded.thenAccept(result -> applications.incrementAndGet()).join());
		assertEquals(0, applications.get());
	}

	@Test void shortByteLimitedPagesContinueUntilTheServerMarksCompletion() {
		AtomicInteger requests = new AtomicInteger();
		var folders = new SharedFolderPages(cursor -> {
			requests.incrementAndGet();
			return CompletableFuture.completedFuture(switch (cursor) {
				case "" -> page(0, 3, "3");
				case "3" -> page(3, 2, "5");
				case "5" -> page(5, 7, "");
				default -> throw new AssertionError("Unexpected continuation: " + cursor);
			});
		}).load().join();
		assertEquals(12, folders.size());
		assertEquals("11", folders.get(11).folderId());
		assertEquals(3, requests.get());
	}

	@Test void rejectsLegacyTruncationButAcceptsSmallLegacyResponses() {
		JsonObject truncated = page(0, 200, "");
		truncated.remove("complete"); truncated.remove("next_cursor");
		assertThrows(CompletionException.class, () -> new SharedFolderPages(cursor -> CompletableFuture.completedFuture(truncated)).load().join());
		JsonObject small = page(0, 2, ""); small.remove("complete"); small.remove("next_cursor");
		assertEquals(2, new SharedFolderPages(cursor -> CompletableFuture.completedFuture(small)).load().join().size());
	}

	@Test void malformedPagesDuplicateIdsAndRepeatedCursorsFailClosed() {
		assertThrows(CompletionException.class, () -> new SharedFolderPages(cursor -> CompletableFuture.completedFuture(new JsonObject())).load().join());
		assertThrows(CompletionException.class, () -> new SharedFolderPages(cursor -> CompletableFuture.completedFuture(page(0, 1, "1"))).load().join());
		assertThrows(CompletionException.class, () -> new SharedFolderPages(cursor -> CompletableFuture.completedFuture(page(0, 1, cursor.isEmpty() ? "1" : ""))).load().join());
		JsonObject inconsistent = page(0, 1, ""); inconsistent.addProperty("complete", false);
		assertThrows(CompletionException.class, () -> new SharedFolderPages(cursor -> CompletableFuture.completedFuture(inconsistent)).load().join());
	}

	@Test void cumulativeMemoryLimitFailsWithoutReturningPartialFolders() {
		assertThrows(CompletionException.class, () -> new SharedFolderPages(cursor -> CompletableFuture.completedFuture(page(0, 1, "")), 1).load().join());
	}

	private static JsonObject page(int start, int count, String next) {
		JsonObject result = new JsonObject();
		JsonArray folders = new JsonArray();
		for (int index = start; index < start + count; index++) {
			JsonObject folder = new JsonObject();
			folder.addProperty("folder_id", "" + index);
			folder.addProperty("revision", 1);
			folder.add("folder", new JsonObject());
			folders.add(folder);
		}
		result.add("folders", folders);
		result.addProperty("next_cursor", next);
		result.addProperty("complete", next.isEmpty());
		return result;
	}
}
