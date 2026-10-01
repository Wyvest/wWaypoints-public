package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class SharingPresenceCacheTest {
	private static final SharingWorldContext WORLD = new SharingWorldContext("server", "world", "dimension", "instance", List.of("Host"));

	@Test void acknowledgedContextDoesNotExpireOrCauseRecurringRenewals() {
		var requests = new ArrayList<CompletableFuture<Boolean>>();
		var time = new AtomicLong(100);
		var cache = cache(requests, time);
		var first = cache.ensure("account", WORLD, false);
		assertSame(first, cache.ensure("account", WORLD, false));
		requests.get(0).complete(true);
		assertTrue(cache.ensure("account", WORLD, false).join());
		assertEquals(1, requests.size());
		for (long now : new long[]{30_000, 63_000, 600_000, 86_400_000}) {
			time.set(now);
			assertTrue(cache.confirmed("account", WORLD));
			assertTrue(cache.ensure("account", WORLD, false).join());
			assertEquals(1, requests.size());
		}
		var renewal = cache.ensure("account", WORLD, true);
		assertFalse(renewal.isDone());
		assertTrue(cache.confirmed("account", WORLD));
		assertEquals(2, requests.size());
		requests.get(1).complete(true);
		time.addAndGet(33_000);
		assertTrue(cache.confirmed("account", WORLD));
		assertTrue(cache.ensure("account", WORLD, false).join());
		assertEquals(2, requests.size());
		cache.clear();
		assertFalse(cache.confirmed("account", WORLD), "lifecycle reset invalidates the acknowledged location");
		cache.ensure("account", WORLD, false);
		assertEquals(3, requests.size());
	}

	@Test void failedExplicitPublicationRetainsOnlyTheLastAcknowledgedLocation() {
		var requests = new ArrayList<CompletableFuture<Boolean>>();
		var cache = cache(requests, new AtomicLong());
		cache.ensure("account", WORLD, false);
		requests.get(0).complete(true);
		var refresh = cache.ensure("account", WORLD, true);
		requests.get(1).completeExceptionally(new IllegalStateException("offline"));
		assertTrue(refresh.isCompletedExceptionally());
		assertTrue(cache.confirmed("account", WORLD));
		assertTrue(cache.ensure("account", WORLD, false).join());
		assertEquals(2, requests.size(), "failure alone must not start a renewal loop");
		var elsewhere = new SharingWorldContext("server", "elsewhere", "dimension", "instance", List.of("Host"));
		cache.ensure("account", elsewhere, false);
		assertFalse(cache.confirmed("account", elsewhere));
		requests.get(2).complete(true);
		assertTrue(cache.confirmed("account", elsewhere));
		assertFalse(cache.confirmed("account", WORLD));
	}

	@Test void changedVisiblePlayersRefreshWithoutSuspendingOtherSharing() {
		var requests = new ArrayList<CompletableFuture<Boolean>>();
		var cache = cache(requests, new AtomicLong(100));
		cache.ensure("account", WORLD, false);
		requests.get(0).complete(true);
		var changed = new SharingWorldContext("server", "world", "dimension", "instance", List.of("Host", "Guest"));
		cache.ensure("account", changed, false);
		assertEquals(2, requests.size());
		assertTrue(cache.confirmed("account", changed));
	}

	@Test void changedVisibilityDuringInitialRequestIsPublishedBeforeDiscoveryContinues() {
		var requests = new ArrayList<CompletableFuture<Boolean>>();
		var cache = cache(requests, new AtomicLong(100));
		cache.ensure("account", WORLD, false);
		var changed = new SharingWorldContext("server", "world", "dimension", "instance", List.of("Guest"));
		var waiting = cache.ensure("account", changed, false);
		var alsoWaiting = cache.ensure("account", changed, false);
		requests.get(0).complete(true);
		assertEquals(2, requests.size());
		assertFalse(waiting.isDone());
		requests.get(1).complete(true);
		assertTrue(waiting.join());
		assertTrue(alsoWaiting.join());
		assertEquals(2, requests.size());
	}

	@Test void failedOrOldAccountAcknowledgementsCannotAuthorizeDiscovery() {
		var requests = new ArrayList<CompletableFuture<Boolean>>();
		var cache = cache(requests, new AtomicLong(100));
		var old = cache.ensure("old", WORLD, false);
		cache.ensure("new", WORLD, false);
		requests.get(0).complete(true);
		assertTrue(old.isCompletedExceptionally());
		assertFalse(cache.confirmed("new", WORLD));
		requests.get(1).complete(false);
		assertFalse(cache.confirmed("new", WORLD));
		cache.clear();
		assertFalse(cache.confirmed("old", WORLD));
	}

	private static SharingPresenceCache cache(List<CompletableFuture<Boolean>> requests, AtomicLong time) {
		return new SharingPresenceCache((token, context) -> {
			var request = new CompletableFuture<Boolean>();
			requests.add(request);
			return request;
		}, time::get);
	}
}
