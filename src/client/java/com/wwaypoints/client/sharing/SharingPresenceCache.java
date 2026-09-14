package com.wwaypoints.client.sharing;

import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;

/** Coalesces presence requests without letting picker refreshes suspend sharing. */
final class SharingPresenceCache {
	static final long REUSE_MS = 32_000L;
	interface Request {
		CompletableFuture<Boolean> send(String token, SharingWorldContext context);
	}
	private final Request request;
	private final LongSupplier clock;
	private String token = "";
	private SharingWorldContext confirmed;
	private long confirmedAt;
	private SharingWorldContext pendingContext;
	private CompletableFuture<Boolean> pending;
	private long generation;
	private long lifecycle;

	SharingPresenceCache(Request request, LongSupplier clock) {
		this.request = request;
		this.clock = clock;
	}

	synchronized boolean confirmed(String token, SharingWorldContext context) {
		return this.token.equals(token) && confirmed != null && confirmed.sameLocation(context)
			&& clock.getAsLong() - confirmedAt <= REUSE_MS;
	}

	synchronized CompletableFuture<Boolean> ensure(String token, SharingWorldContext context, boolean heartbeat) {
		if (!this.token.equals(token)) { clear(); this.token = token; }
		if (pendingContext != null && !pendingContext.sameLocation(context)
			|| pendingContext == null && confirmed != null && !confirmed.sameLocation(context)) lifecycle++;
		// Manual discovery needs current visibility, but never invalidates the last
		// successful location acknowledgement while a replacement is in flight.
		if (!heartbeat && confirmed(token, context) && confirmed.visiblePlayers().equals(context.visiblePlayers()))
			return CompletableFuture.completedFuture(true);
		if (pending != null && pendingContext.sameLocation(context)) {
			if (pendingContext.visiblePlayers().equals(context.visiblePlayers())) return pending;
			long epoch = lifecycle;
			return pending.thenCompose(ignored -> {
				synchronized (this) {
					if (epoch != lifecycle) return CompletableFuture.failedFuture(new IllegalStateException("Sharing context changed."));
					return ensure(token, context, false);
				}
			});
		}
		long epoch = ++generation;
		pendingContext = context;
		CompletableFuture<Boolean> result = new CompletableFuture<>();
		pending = result;
		request.send(token, context).whenComplete((online, error) -> {
			boolean current;
			synchronized (this) {
				current = epoch == generation;
				if (current) {
					pending = null;
					pendingContext = null;
					if (error == null && Boolean.TRUE.equals(online)) {
						confirmed = context;
						confirmedAt = clock.getAsLong();
					}
				}
			}
			if (!current) result.completeExceptionally(new IllegalStateException("Sharing context changed."));
			else if (error != null) result.completeExceptionally(error);
			else if (!Boolean.TRUE.equals(online)) result.completeExceptionally(new IllegalStateException("Could not confirm sharing presence."));
			else result.complete(true);
		});
		return result;
	}

	synchronized void clear() {
		generation++;
		lifecycle++;
		token = "";
		confirmed = null;
		confirmedAt = 0;
		pending = null;
		pendingContext = null;
	}
}
