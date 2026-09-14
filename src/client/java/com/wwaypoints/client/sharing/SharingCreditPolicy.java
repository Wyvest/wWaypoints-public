package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;

/** Session-scoped display policy; server quotes and sends still enforce authorization. */
public final class SharingCreditPolicy {
	private static volatile String session = "";
	private static volatile boolean enabled;
	private SharingCreditPolicy() { }

	static synchronized void accept(String token, JsonObject response) {
		session = token;
		enabled = enabled(response);
	}

	static boolean enabled(JsonObject response) {
		return response.has("credits_enabled") && !response.get("credits_enabled").isJsonNull()
			&& response.get("credits_enabled").getAsBoolean();
	}

	public static boolean enabled() {
		return enabled && !session.isBlank() && session.equals(SharingAuthService.get().sessionToken());
	}
}
