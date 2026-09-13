package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;

/** Converts server heartbeat ages to conservative local times without comparing machine clocks. */
final class PartyPresenceObservations {
	private PartyPresenceObservations() { }

	static Map<String, Long> decode(String header, long requestStartedAt) {
		if (header == null || header.isBlank() || requestStartedAt <= 0L) return Map.of();
		try {
			var value = JsonParser.parseString(header);
			if (!value.isJsonObject()) return Map.of();
			Map<String, Long> observations = new HashMap<>();
			for (var entry : value.getAsJsonObject().entrySet()) {
				if (!entry.getKey().matches("[A-Za-z0-9_]{1,16}") || !entry.getValue().isJsonPrimitive()
					|| !entry.getValue().getAsJsonPrimitive().isNumber()) continue;
				long age = entry.getValue().getAsBigDecimal().longValueExact();
				if (age < 0L || age >= requestStartedAt) continue;
				// Starting at request dispatch, rather than receipt, cannot turn transport delay into freshness.
				observations.put(entry.getKey(), requestStartedAt - age);
			}
			return Map.copyOf(observations);
		} catch (RuntimeException invalidMetadata) {
			// Optional metadata must never break folder synchronization with an older/malformed response.
			return Map.of();
		}
	}
}
