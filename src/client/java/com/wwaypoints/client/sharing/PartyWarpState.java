package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;

/** Fixed-purpose capability metadata. Missing or malformed capabilities fail closed. */
record PartyWarpState(boolean supported, boolean policyReady, boolean allowed, String leader,
	long cooldownUntil, String requestId, long requestExpiresAt) {
	static final PartyWarpState NONE = new PartyWarpState(false, false, false, "", 0, "", 0);

	static PartyWarpState parse(JsonObject value) {
		if (value == null) return NONE;
		try {
			return new PartyWarpState(flag(value, "supported"), flag(value, "policy_ready"), flag(value, "allowed"),
				string(value, "leader_username"), number(value, "cooldown_until_epoch_ms"),
				string(value, "request_id"), number(value, "request_expires_at_epoch_ms"));
		} catch (RuntimeException malformed) { return NONE; }
	}

	String disabledReason(boolean powered, boolean connected, boolean localLeader, boolean localAllowed,
		String owner, long now, boolean pending) {
		if (!powered) return "This party is not powered by a Patreon member. Warp is unavailable.";
		if (localLeader) return connected ? "" : "Your Hoplite party leadership must be confirmed before warping.";
		if (!connected || !supported || !policyReady || !leader.equalsIgnoreCase(owner))
			return "The party leader must be online with a compatible wWaypoints client.";
		if (!allowed) return "The party leader has this feature disabled.";
		if (now < cooldownUntil) return "Party warp is on cooldown for " + ((cooldownUntil - now + 999) / 1000) + "s.";
		if (pending) return "Requesting party warp…";
		return "";
	}

	boolean claimable(String owner, long now) {
		return supported && policyReady && allowed && leader.equalsIgnoreCase(owner)
			&& requestId.matches("[0-9a-f]{32}") && now < requestExpiresAt;
	}

	private static boolean flag(JsonObject value, String key) {
		return value.has(key) && value.get(key).isJsonPrimitive()
			&& value.getAsJsonPrimitive(key).isBoolean() && value.get(key).getAsBoolean();
	}
	private static String string(JsonObject value, String key) {
		return value.has(key) && value.get(key).isJsonPrimitive() && value.getAsJsonPrimitive(key).isString()
			? value.get(key).getAsString() : "";
	}
	private static long number(JsonObject value, String key) {
		return value.has(key) ? value.get(key).getAsLong() : 0;
	}
}
