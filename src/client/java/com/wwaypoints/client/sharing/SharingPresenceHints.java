package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;

/** Optional socket fingerprints; missing or invalid scope data retains legacy refreshes. */
final class SharingPresenceHints {
	private boolean known;
	private long network, world;

	void reset() { known = false; network = world = 0L; }

	int accept(JsonObject event, boolean legacyChanged) {
		long nextNetwork = fingerprint(event, "presence_network");
		long nextWorld = fingerprint(event, "presence_world");
		if (nextNetwork == 0L || nextWorld == 0L) {
			reset();
			return legacyChanged ? SharingLiveConnection.PRESENCE : 0;
		}
		int refresh = 0;
		if (!known || nextNetwork != network) refresh = SharingLiveConnection.PRESENCE;
		else if (nextWorld != world) refresh = SharingLiveConnection.WORLD_PRESENCE;
		else if (legacyChanged) refresh = SharingLiveConnection.PRESENCE;
		network = nextNetwork;
		world = nextWorld;
		known = true;
		return refresh;
	}

	private static long fingerprint(JsonObject event, String name) {
		try {
			var value = event.get(name);
			if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return 0L;
			java.math.BigDecimal number = value.getAsBigDecimal();
			long revision = number.longValueExact();
			return revision > 0L ? revision : 0L;
		} catch (RuntimeException invalid) { return 0L; }
	}
}
