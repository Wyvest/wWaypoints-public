package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;

/** Session-scoped display policy; server quotes and sends still enforce authorization. */
public final class SharingCreditPolicy {
	private static volatile String session = "";
	private static volatile boolean enabled;
	private static boolean unlimited;
	private static java.time.Instant unlimitedUntil;
	private static Long balance;
	private static boolean accepting;
	private static java.time.Instant expiresAt;
	private SharingCreditPolicy() { }

	static synchronized void accept(String token, JsonObject response) {
		if (!session.equals(token)) { balance = null; accepting = false; expiresAt = null; }
		session = token;
		enabled = enabled(response);
		unlimited = unlimited(response, java.time.Instant.now());
		unlimitedUntil = unlimited ? java.time.LocalDate.parse(response.get("unlimited_sharing_expires_on").getAsString()).atStartOfDay(java.time.ZoneId.of("America/Toronto")).toInstant() : null;
		if (response.has("balance") && !response.get("balance").isJsonNull())
			balance = response.get("balance").getAsLong();
		if (response.has("accepting") && !response.get("accepting").isJsonNull())
			accepting = response.get("accepting").getAsBoolean();
		// Session responses can have their own expires_at; only quotes define the credit window.
		if (response.has("accepting") && response.has("expires_at")) {
			String expiry = response.get("expires_at").isJsonNull() ? "" : response.get("expires_at").getAsString();
			expiresAt = expiry.isBlank() ? null : java.time.Instant.parse(expiry);
		}
		if (!enabled) { balance = null; accepting = false; expiresAt = null; }
	}

	/** Presentation only: never used to authorize a send or calculate a wallet balance. */
	public static synchronized boolean exhausted() {
		return exhaustedForSession(SharingAuthService.get().sessionToken(), java.time.Instant.now());
	}

	static synchronized boolean exhaustedForSession(String token, java.time.Instant now) {
		return !token.isBlank() && session.equals(token) && !(unlimited && now.isBefore(unlimitedUntil)) && exhausted(enabled, accepting, balance, expiresAt, now);
	}

	static synchronized void rejected(String token, String code) {
		if (!session.equals(token)) return;
		if ("credit_expired".equals(code)) accepting = false;
		if ("credit_disabled".equals(code)) { enabled = false; accepting = false; balance = null; expiresAt = null; }
	}

	static boolean exhausted(boolean enabled, boolean accepting, Long balance, java.time.Instant expiry, java.time.Instant now) {
		return enabled && accepting && balance != null && balance == 0 && (expiry == null || now.isBefore(expiry));
	}

	static boolean enabled(JsonObject response) {
		return response.has("credits_enabled") && !response.get("credits_enabled").isJsonNull()
			&& response.get("credits_enabled").getAsBoolean();
	}

	static boolean unlimited(JsonObject response, java.time.Instant now) {
		try {
			return response.has("unlimited_sharing_enabled") && response.get("unlimited_sharing_enabled").getAsBoolean()
				&& response.has("unlimited_sharing_active") && response.get("unlimited_sharing_active").getAsBoolean()
				&& now.isBefore(java.time.LocalDate.parse(response.get("unlimited_sharing_expires_on").getAsString())
					.atStartOfDay(java.time.ZoneId.of("America/Toronto")).toInstant());
		} catch (RuntimeException invalid) { return false; }
	}

	public static synchronized String trialDescription() {
		return unlimited() ? "Unlimited waypoint and preset sends, without credits, until "
			+ unlimitedUntil.atZone(java.time.ZoneId.of("America/Toronto")).toLocalDate()
			+ ". Backend rate limits apply. Free accounts own 1 shared folder; paid accounts own 10." : "";
	}

	public static synchronized boolean unlimited() {
		return unlimited && java.time.Instant.now().isBefore(unlimitedUntil) && !session.isBlank() && session.equals(SharingAuthService.get().sessionToken());
	}

	public static boolean enabled() {
		return !unlimited() && enabled && !session.isBlank() && session.equals(SharingAuthService.get().sessionToken());
	}
}
