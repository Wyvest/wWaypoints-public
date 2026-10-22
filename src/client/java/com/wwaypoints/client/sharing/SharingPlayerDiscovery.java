package com.wwaypoints.client.sharing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

/** World-scoped discovery previews and shared requests for the recipient pickers. */
final class SharingPlayerDiscovery {
	private static final long FRESH_MS = 3_000;
	static final long REFRESH_INTERVAL_MS = 3_000;
	private static final long PREVIEW_MS = 30_000;
	interface Request {
		CompletableFuture<List<SharingApiClient.Player>> send(String token, SharingWorldContext context, boolean network);
	}
	private final SharingPresenceCache presence;
	private final Request request;
	private final LongSupplier clock;
	private final BiConsumer<Runnable, Long> schedule;
	private final Map<Boolean, Entry> entries = new HashMap<>();
	private String token = "";
	private SharingWorldContext context;
	private long generation, revision, nextRequestAt;

	SharingPlayerDiscovery(SharingPresenceCache presence, Request request, LongSupplier clock) {
		this(presence, request, clock, (task, delay) -> CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS).execute(task));
	}

	SharingPlayerDiscovery(SharingPresenceCache presence, Request request, LongSupplier clock,
		BiConsumer<Runnable, Long> schedule) {
		this.presence = presence;
		this.request = request;
		this.clock = clock;
		this.schedule = schedule;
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
		if (!forceRefresh && entry.revision == revision && entry.players != null && clock.getAsLong() - entry.at <= FRESH_MS)
			return CompletableFuture.completedFuture(entry.players);
		if (entry.pending != null) return entry.pending;
		long epoch = generation;
		CompletableFuture<List<SharingApiClient.Player>> result = new CompletableFuture<>();
		entry.pending = result;
		long now = clock.getAsLong();
		long delay = Math.max(0, nextRequestAt - now);
		nextRequestAt = now + delay + Math.max(REFRESH_INTERVAL_MS, SharingStreamPace.current().discoveryMillis());
		if (delay == 0) dispatch(token, network, entry, result, epoch);
		else schedule.accept(() -> dispatch(token, network, entry, result, epoch), delay);
		return result;
	}

	private void dispatch(String token, boolean network, Entry entry,
		CompletableFuture<List<SharingApiClient.Player>> result, long epoch) {
		final SharingWorldContext requestedContext;
		final long requestedRevision;
		synchronized (this) {
			if (epoch != generation) {
				result.completeExceptionally(new IllegalStateException("Sharing context changed."));
				return;
			}
			requestedContext = context;
			requestedRevision = revision;
		}
		presence.ensure(token, requestedContext, false).thenCompose(ignored -> {
			synchronized (this) {
				if (epoch != generation) return CompletableFuture.<List<SharingApiClient.Player>>failedFuture(
					new IllegalStateException("Sharing context changed."));
				return request.send(token, requestedContext, network);
			}
		})
			.whenComplete((players, error) -> {
				synchronized (this) {
					entry.pending = null;
					if (epoch != generation) {
						result.completeExceptionally(new IllegalStateException("Sharing context changed."));
						return;
					}
					if (error == null) {
						entry.players = List.copyOf(players); entry.at = clock.getAsLong(); entry.revision = requestedRevision;
					}
				}
				if (error == null) result.complete(entry.players);
				else result.completeExceptionally(error);
			});
	}

	private void select(String token, SharingWorldContext context) {
		if (!this.token.equals(token) || !context.sameLocation(this.context)) {
			clear();
			this.token = token;
		} else if (!context.equals(this.context)) invalidate();
		this.context = context;
	}

	/** Keep verified previews and pending demand through visibility/presence churn. */
	synchronized void invalidate() { revision++; }

	synchronized void clear() {
		generation++;
		entries.clear();
		nextRequestAt = 0;
		token = "";
		context = null;
	}

	private static final class Entry {
		List<SharingApiClient.Player> players;
		long at, revision;
		CompletableFuture<List<SharingApiClient.Player>> pending;
	}
}
