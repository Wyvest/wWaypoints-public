package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class SharingRequestQueueTest {
	@Test void burstQuotesStayBoundedAndAllRecipientsFinish() {
		var queue = new SharingRequestQueue(2, Runnable::run);
		var exchanges = new ArrayList<CompletableFuture<Integer>>();
		var results = new ArrayList<CompletableFuture<Integer>>();
		var active = new AtomicInteger();
		var peak = new AtomicInteger();
		for (int index = 0; index < 24; index++) {
			int recipient = index;
			results.add(queue.submit(() -> {
				peak.accumulateAndGet(active.incrementAndGet(), Math::max);
				var exchange = new CompletableFuture<Integer>();
				exchanges.add(exchange);
				return exchange.thenApply(value -> { active.decrementAndGet(); return recipient; });
			}));
		}
		assertEquals(2, exchanges.size());
		for (int index = 0; index < 24; index++) exchanges.get(index).complete(index);
		assertEquals(2, peak.get());
		for (int index = 0; index < 24; index++) assertEquals(index, results.get(index).join());
	}

	@Test void newlyEstablishedCooldownStopsEveryWaitingQuoteBeforeDispatch() {
		var queue = new SharingRequestQueue(1, Runnable::run);
		var first = new CompletableFuture<Void>();
		var paused = new AtomicBoolean();
		var networkCalls = new AtomicInteger();
		queue.submit(() -> { networkCalls.incrementAndGet(); return first; });
		var results = new ArrayList<CompletableFuture<Void>>();
		for (int index = 0; index < 20; index++) results.add(queue.submit(() -> {
			if (paused.get()) throw new SharingApiClient.SharingApiException(429, "sharing_rate_limited", 9_000);
			networkCalls.incrementAndGet(); return CompletableFuture.completedFuture(null);
		}));
		paused.set(true);
		first.completeExceptionally(new SharingApiClient.SharingApiException(429, "sharing_rate_limited", 9_000));
		for (var result : results) assertThrows(CompletionException.class, result::join);
		assertEquals(1, networkCalls.get());
	}

	@Test void queuedWorkRevalidatesContextAndCapturesLatestStateAtDispatch() {
		var queue = new SharingRequestQueue(1, Runnable::run);
		var first = new CompletableFuture<String>();
		queue.submit(() -> first);
		var latest = new java.util.concurrent.atomic.AtomicReference<>("original");
		var valid = new AtomicBoolean(true);
		var result = queue.submit(() -> CompletableFuture.completedFuture(latest.get()));
		var stale = queue.submit(() -> {
			if (!valid.get()) return CompletableFuture.failedFuture(new IllegalStateException("Context changed"));
			return CompletableFuture.completedFuture("wrong world");
		});
		latest.set("edit while waiting"); valid.set(false); first.complete("first");
		assertEquals("edit while waiting", result.join());
		assertThrows(CompletionException.class, stale::join);
	}
}
