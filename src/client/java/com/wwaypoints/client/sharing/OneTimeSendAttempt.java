package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** A logical send keeps its exact authorization and snapshot until its outcome is known. */
final class OneTimeSendAttempt {
	/** Delivery to the backend is retried a bounded number of times; the record outlives the retries. */
	static final int MAX_ATTEMPTS = 5;
	final String requestId;
	final JsonObject body;
	final SharingWorldContext context;
	final String account;
	final String username;
	SharingApiClient.CreditQuote quote;
	boolean inFlight;
	private int attempts;
	private boolean zeroCostOnly;

	OneTimeSendAttempt(String account, SharingWorldContext context, String username, JsonObject body) {
		this(UUID.randomUUID().toString(), account, context, username, body);
	}

	OneTimeSendAttempt(String requestId, String account, SharingWorldContext context, String username, JsonObject body) {
		this.requestId = UUID.fromString(requestId).toString();
		this.account = account;
		this.context = context;
		this.username = username;
		this.body = body.deepCopy();
	}

	/** True once this send has been dispatched at least once and its outcome is still unknown. */
	boolean attempted() { return attempts > 0; }

	int attemptCount() { return attempts; }

	/** Exhausted sends stop being retried, but the request ID stays so a delivered send is never charged twice. */
	boolean exhausted() { return attempts >= MAX_ATTEMPTS; }

	void recordAttempt() { attempts++; }
	void recordAttempt(Runnable admission) { admission.run(); recordAttempt(); }

	/** Nothing reached the backend and nothing was journalled, so the attempt must not be counted. */
	void discardAttempt() { if (attempts > 0) attempts--; }

	/** Recovered sends were dispatched at least once, even when an older journal recorded no count. */
	void restoreAttempts(int count) { attempts = Math.max(1, Math.min(MAX_ATTEMPTS, count)); }

	void authorize(SharingApiClient.CreditQuote quote) {
		if (attempted()) throw new IllegalStateException("Cannot change an unresolved send authorization");
		this.quote = quote;
		zeroCostOnly = false;
	}

	CompletableFuture<Void> prepareAuthorization(boolean knownFree, Supplier<CompletableFuture<SharingApiClient.CreditQuote>> requestQuote) {
		if (attempted()) return CompletableFuture.completedFuture(null);
		if (knownFree) {
			// This is a local spending cap, not a fabricated server quote or wallet balance.
			quote = null;
			zeroCostOnly = true;
			return CompletableFuture.completedFuture(null);
		}
		return requestQuote.get().thenAccept(this::authorize);
	}

	int maximumCost() { return zeroCostOnly ? 0 : quote.creditsRequired(); }
}
