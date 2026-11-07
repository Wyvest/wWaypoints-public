package com.wwaypoints.client.sharing;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/** Maps server deadlines to this client's clock without assuming synchronized machines. */
record PartyWarpClock(long serverTime, long startedAt, long receivedAt) {
	static final PartyWarpClock UNKNOWN = new PartyWarpClock(0, 0, 0);

	static PartyWarpClock from(String date, long startedAt, long receivedAt) {
		try {
			return new PartyWarpClock(ZonedDateTime.parse(date, DateTimeFormatter.RFC_1123_DATE_TIME)
				.toInstant().toEpochMilli(), startedAt, receivedAt);
		} catch (RuntimeException invalid) { return UNKNOWN; }
	}

	PartyWarpState localize(PartyWarpState state) {
		if (serverTime == 0) return state;
		// Date has whole-second precision. Expiry uses the earliest safe deadline;
		// cooldown uses the latest, including response latency. Claims remain server-authorized.
		return new PartyWarpState(state.supported(), state.policyReady(), state.allowed(), state.leader(),
			state.cooldownUntil() == 0 ? 0 : receivedAt + state.cooldownUntil() - serverTime,
			state.requestId(), state.requestExpiresAt() == 0 ? 0
				: startedAt + state.requestExpiresAt() - serverTime - 999);
	}
}
