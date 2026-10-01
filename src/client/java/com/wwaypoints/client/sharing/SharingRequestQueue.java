package com.wwaypoints.client.sharing;

import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/** Starts bounded request work on its owning thread, capturing state at dispatch. */
final class SharingRequestQueue {
	private final int limit;
	private final Executor owner;
	private final ArrayDeque<Runnable> waiting = new ArrayDeque<>();
	private int active;

	SharingRequestQueue(int limit, Executor owner) {
		if (limit < 1) throw new IllegalArgumentException("Positive concurrency required");
		this.limit = limit;
		this.owner = owner;
	}

	<T> CompletableFuture<T> submit(Supplier<CompletableFuture<T>> request) {
		CompletableFuture<T> result = new CompletableFuture<>();
		owner.execute(() -> {
			waiting.add(() -> {
				CompletableFuture<T> exchange;
				try { exchange = request.get(); }
				catch (Throwable error) { exchange = CompletableFuture.failedFuture(error); }
				exchange.whenComplete((value, error) -> owner.execute(() -> {
					active--;
					if (error == null) result.complete(value); else result.completeExceptionally(error);
					pump();
				}));
			});
			pump();
		});
		return result;
	}

	private void pump() {
		while (active < limit && !waiting.isEmpty()) {
			active++;
			waiting.removeFirst().run();
		}
	}
}
