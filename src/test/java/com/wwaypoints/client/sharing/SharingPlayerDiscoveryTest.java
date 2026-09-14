package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class SharingPlayerDiscoveryTest {
	private static final SharingWorldContext WORLD = new SharingWorldContext("s", "w", "d", "i", List.of("Host"));
	private static final List<SharingApiClient.Player> PLAYERS = List.of(new SharingApiClient.Player("Guest", "uuid", true, true));

	@Test void prefetchAndPickerShareRequestAndRefreshDoesNotRepeatPresence() {
		var presenceCalls = new AtomicInteger();
		var time = new AtomicLong(100);
		var requests = new ArrayList<CompletableFuture<List<SharingApiClient.Player>>>();
		var presence = new SharingPresenceCache((token, world) -> {
			presenceCalls.incrementAndGet(); return CompletableFuture.completedFuture(true);
		}, time::get);
		var discovery = discovery(presence, time, requests);
		var prefetch = discovery.load("account", WORLD, false, false);
		assertSame(prefetch, discovery.load("account", WORLD, true, false));
		requests.get(0).complete(PLAYERS);
		assertEquals(PLAYERS, discovery.load("account", WORLD, false, false).join());
		assertEquals(1, requests.size());
		discovery.load("account", WORLD, true, false);
		assertEquals(2, requests.size());
		assertEquals(1, presenceCalls.get());
		assertEquals(PLAYERS, discovery.recent("account", WORLD, false));
	}

	@Test void recentRowsExpireAndNeverLeakAcrossAccountsOrWorlds() {
		var time = new AtomicLong(100);
		var presence = new SharingPresenceCache((token, world) -> CompletableFuture.completedFuture(true), time::get);
		var discovery = new SharingPlayerDiscovery(presence, (token, world, network) -> CompletableFuture.completedFuture(PLAYERS), time::get);
		discovery.load("account", WORLD, false, false).join();
		time.addAndGet(4_000);
		assertEquals(PLAYERS, discovery.recent("account", WORLD, false));
		assertTrue(discovery.recent("account", WORLD, true).isEmpty());
		time.addAndGet(30_000);
		assertTrue(discovery.recent("account", WORLD, false).isEmpty());
		discovery.load("account", WORLD, false, false).join();
		assertTrue(discovery.recent("other", WORLD, false).isEmpty());
		discovery.load("account", WORLD, false, false).join();
		assertTrue(discovery.recent("account", new SharingWorldContext("s", "other", "d", "i", List.of()), false).isEmpty());
	}

	@Test void automaticRefreshUsesFreshCacheAndManualRefreshBypassesIt() {
		var time = new AtomicLong(100);
		var requests = new ArrayList<CompletableFuture<List<SharingApiClient.Player>>>();
		var presence = new SharingPresenceCache((token, world) -> CompletableFuture.completedFuture(true), time::get);
		var discovery = discovery(presence, time, requests);
		discovery.load("account", WORLD, false, false);
		requests.get(0).complete(PLAYERS);
		time.addAndGet(3_000);
		assertEquals(PLAYERS, discovery.load("account", WORLD, false, false).join());
		assertEquals(1, requests.size());
		time.incrementAndGet();
		var automatic = discovery.load("account", WORLD, false, false);
		assertEquals(2, requests.size());
		assertSame(automatic, discovery.load("account", WORLD, false, false));
		requests.get(1).complete(PLAYERS);
		discovery.load("account", WORLD, true, false);
		assertEquals(3, requests.size());
		requests.get(2).complete(PLAYERS);
	}

	@Test void clearedInflightResultsCannotRepopulatePreview() {
		var time = new AtomicLong(100);
		var requests = new ArrayList<CompletableFuture<List<SharingApiClient.Player>>>();
		var presence = new SharingPresenceCache((token, world) -> CompletableFuture.completedFuture(true), time::get);
		var discovery = discovery(presence, time, requests);
		var old = discovery.load("account", WORLD, false, false);
		discovery.clear();
		requests.get(0).complete(PLAYERS);
		assertTrue(old.isCompletedExceptionally());
		assertTrue(discovery.recent("account", WORLD, false).isEmpty());
	}

	private static SharingPlayerDiscovery discovery(SharingPresenceCache presence, AtomicLong time,
		List<CompletableFuture<List<SharingApiClient.Player>>> requests) {
		return new SharingPlayerDiscovery(presence, (token, world, network) -> {
			var request = new CompletableFuture<List<SharingApiClient.Player>>(); requests.add(request); return request;
		}, time::get);
	}
}
