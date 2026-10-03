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
		time.addAndGet(SharingPlayerDiscovery.REFRESH_INTERVAL_MS);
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
		time.addAndGet(SharingPlayerDiscovery.REFRESH_INTERVAL_MS);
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

	@Test void visibilityChurnPreservesPreviewAndCoalescesLatestDemand() {
		var time = new AtomicLong(100);
		var tasks = new ArrayList<Runnable>();
		var requests = new ArrayList<CompletableFuture<List<SharingApiClient.Player>>>();
		var contexts = new ArrayList<SharingWorldContext>();
		var presence = new SharingPresenceCache((token, world) -> CompletableFuture.completedFuture(true), time::get);
		var discovery = new SharingPlayerDiscovery(presence, (token, world, network) -> {
			contexts.add(world);
			var request = new CompletableFuture<List<SharingApiClient.Player>>(); requests.add(request); return request;
		}, time::get, (task, delay) -> {
			assertTrue(delay > 0); tasks.add(task);
		});
		discovery.load("account", WORLD, false, true);
		requests.get(0).complete(PLAYERS);
		CompletableFuture<List<SharingApiClient.Player>> pending = null;
		SharingWorldContext latest = WORLD;
		for (int change = 0; change < 100; change++) {
			time.addAndGet(10);
			latest = new SharingWorldContext("s", "w", "d", "i", List.of("Host", "Lobby" + change));
			discovery.invalidate();
			var read = discovery.load("account", latest, false, true);
			if (pending == null) pending = read;
			else assertSame(pending, read);
			assertEquals(PLAYERS, discovery.recent("account", latest, true));
		}
		assertEquals(1, tasks.size());
		assertEquals(1, requests.size(), "TAB events cannot spend a discovery burst while waiting");
		time.set(3_100);
		tasks.remove(0).run();
		assertEquals(latest, contexts.get(1), "Dispatch uses the newest visibility, not the first queued snapshot");
		requests.get(1).complete(PLAYERS);
		assertEquals(PLAYERS, pending.join());
		assertEquals(2, requests.size());
		assertTrue(tasks.isEmpty(), "A successful read never arms another request");
	}

	@Test void visibilityChangesDoNotCancelInflightDiscoveryOrItsVerifiedPreview() {
		var time = new AtomicLong(100);
		var requests = new ArrayList<CompletableFuture<List<SharingApiClient.Player>>>();
		var presence = new SharingPresenceCache((token, world) -> CompletableFuture.completedFuture(true), time::get);
		var discovery = discovery(presence, time, requests);
		var read = discovery.load("account", WORLD, false, true);
		var changed = new SharingWorldContext("s", "w", "d", "i", List.of("Host", "NewLobbyPlayer"));
		assertSame(read, discovery.load("account", changed, false, true));
		requests.get(0).complete(PLAYERS);
		assertEquals(PLAYERS, read.join());
		assertEquals(PLAYERS, discovery.recent("account", changed, true));
	}

	@Test void worldAndNetworkReadsShareCadenceAndObsoleteQueuedReadsNeverDispatch() {
		var time = new AtomicLong(100);
		var tasks = new ArrayList<Runnable>();
		var delays = new ArrayList<Long>();
		var calls = new AtomicInteger();
		var presence = new SharingPresenceCache((token, world) -> CompletableFuture.completedFuture(true), time::get);
		var discovery = new SharingPlayerDiscovery(presence, (token, world, network) -> {
			calls.incrementAndGet(); return CompletableFuture.completedFuture(PLAYERS);
		}, time::get, (task, delay) -> { tasks.add(task); delays.add(delay); });
		discovery.load("account", WORLD, false, false).join();
		var queued = discovery.load("account", WORLD, true, true);
		assertSame(queued, discovery.load("account", WORLD, true, true));
		assertEquals(List.of(3_000L), delays);
		assertEquals(1, calls.get());
		discovery.clear();
		time.addAndGet(3_000);
		tasks.remove(0).run();
		assertTrue(queued.isCompletedExceptionally());
		assertEquals(1, calls.get(), "World/account reset cancels queued demand before presence or HTTP");
	}

	@Test void contextResetDuringPresenceCannotStartAnObsoleteDiscoveryRequest() {
		var time = new AtomicLong(100);
		var acknowledgement = new CompletableFuture<Boolean>();
		var calls = new AtomicInteger();
		var presence = new SharingPresenceCache((token, world) -> acknowledgement, time::get);
		var discovery = new SharingPlayerDiscovery(presence, (token, world, network) -> {
			calls.incrementAndGet(); return CompletableFuture.completedFuture(PLAYERS);
		}, time::get);
		var read = discovery.load("account", WORLD, false, false);
		discovery.clear();
		acknowledgement.complete(true);
		assertTrue(read.isCompletedExceptionally());
		assertEquals(0, calls.get());
	}

	private static SharingPlayerDiscovery discovery(SharingPresenceCache presence, AtomicLong time,
		List<CompletableFuture<List<SharingApiClient.Player>>> requests) {
		return new SharingPlayerDiscovery(presence, (token, world, network) -> {
			var request = new CompletableFuture<List<SharingApiClient.Player>>(); requests.add(request); return request;
		}, time::get);
	}
}
