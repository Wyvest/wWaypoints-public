package com.wwaypoints.client.screen;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Bounds retries from per-frame face rendering and always releases failed loads. */
final class RemoteSkinRequests {
	private static final long RETRY_DELAY_MS = 60_000;
	private final Set<UUID> pending = ConcurrentHashMap.newKeySet();
	private final Map<UUID, Long> retryAt = new ConcurrentHashMap<>();
	private final LongSupplier clock;

	RemoteSkinRequests() { this(System::currentTimeMillis); }
	RemoteSkinRequests(LongSupplier clock) { this.clock = clock; }

	<T> void request(UUID uuid, Supplier<CompletableFuture<T>> start, Consumer<T> accept, Consumer<Throwable> failure) {
		if (clock.getAsLong() < retryAt.getOrDefault(uuid, 0L) || !pending.add(uuid)) return;
		try {
			start.get().whenComplete((skin, error) -> {
				try {
					if (error != null) failure.accept(error);
					else if (skin != null) accept.accept(skin);
				} finally {
					complete(uuid);
				}
			});
		} catch (RuntimeException | LinkageError error) {
			complete(uuid);
			failure.accept(error);
		}
	}

	private void complete(UUID uuid) {
		// Empty/default results must not start another network request next frame.
		retryAt.put(uuid, clock.getAsLong() + RETRY_DELAY_MS);
		pending.remove(uuid);
	}
}
