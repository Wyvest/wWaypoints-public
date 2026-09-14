package com.wwaypoints.client.sharing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;

/** World-scoped discovery previews and shared requests for the recipient pickers. */
final class SharingPlayerDiscovery {
	private static final long FRESH_MS = 3_000;
	private static final long PREVIEW_MS = 30_000;
	interface Request {
		CompletableFuture<List<SharingApiClient.Player>> send(String token, SharingWorldContext context, boolean network);
	}
	private final SharingPresenceCache presence;
	private final Request request;
	private final LongSupplier clock;
	private final Map<Boolean, Entry> entries = new HashMap<>();
	private String token = "";
	private SharingWorldContext context;
	private long generation;

	SharingPlayerDiscovery(SharingPresenceCache presence, Request request, LongSupplier clock) {
		this.presence = presence;
		this.request = request;
		this.clock = clock;
	}

	synchronized List<SharingApiClient.Player> recent(String token, SharingWorldContext context, boolean network) {
		select(token, context);
		Entry entry = entries.get(network);
		return entry != null && entry.players != null && clock.getAsLong() - entry.at <= PREVIEW_MS ? entry.players : List.of();
	}

	synchronized CompletableFuture<List<SharingApiClient.Player>> load(String token, SharingWorldContext context,
		boolean forceRefresh, boolean network) {
		select(token, context);
		Entry entry = entries.computeIfAbsent(network, ignored -> new Entry());
		if (!forceRefresh && entry.players != null && clock.getAsLong() - entry.at <= FRESH_MS)
			return CompletableFuture.completedFuture(entry.players);
		if (entry.pending != null) return entry.pending;
		long epoch = generation;
		CompletableFuture<List<SharingApiClient.Player>> result = new CompletableFuture<>();
		entry.pending = result;
		presence.ensure(token, context, false).thenCompose(ignored -> request.send(token, context, network))
			.whenComplete((players, error) -> {
				synchronized (this) {
					entry.pending = null;
					if (epoch != generation) {
						result.completeExceptionally(new IllegalStateException("Sharing context changed."));
						return;
					}
					if (error == null) { entry.players = List.copyOf(players); entry.at = clock.getAsLong(); }
				}
				if (error == null) result.complete(entry.players);
				else result.completeExceptionally(error);
			});
		return result;
	}

	private void select(String token, SharingWorldContext context) {
		if (!this.token.equals(token) || !context.equals(this.context)) {
			clear();
			this.token = token;
			this.context = context;
		}
	}

	synchronized void clear() {
		generation++;
		entries.clear();
		token = "";
		context = null;
	}

	private static final class Entry {
		List<SharingApiClient.Player> players;
		long at;
		CompletableFuture<List<SharingApiClient.Player>> pending;
	}
}
