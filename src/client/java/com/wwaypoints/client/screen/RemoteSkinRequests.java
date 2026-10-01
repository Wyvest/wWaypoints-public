package com.wwaypoints.client.screen;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** A face rendering again never creates another remote lookup for the same UUID. */
final class RemoteSkinRequests {
	private final Set<UUID> requested = ConcurrentHashMap.newKeySet();

	<T> void request(UUID uuid, Supplier<CompletableFuture<T>> start, Consumer<T> accept, Consumer<Throwable> failure) {
		if (!requested.add(uuid)) return;
		try {
			start.get().whenComplete((skin, error) -> {
				if (error != null) failure.accept(error);
				else if (skin != null) accept.accept(skin);
			});
		} catch (RuntimeException | LinkageError error) {
			failure.accept(error);
		}
	}
}
