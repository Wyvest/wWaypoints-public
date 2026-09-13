package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import java.util.UUID;

/** A logical send keeps its exact authorization and snapshot until its outcome is known. */
final class OneTimeSendAttempt {
	final String requestId;
	final JsonObject body;
	final SharingWorldContext context;
	final String account;
	final String username;
	SharingApiClient.CreditQuote quote;
	boolean attempted;
	boolean inFlight;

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

	void authorize(SharingApiClient.CreditQuote quote) {
		if (attempted) throw new IllegalStateException("Cannot change an unresolved send authorization");
		this.quote = quote;
	}

	int maximumCost() { return quote.creditsRequired(); }
}
