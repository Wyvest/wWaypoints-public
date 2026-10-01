package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Party hints request reads; successful reads never start an idle polling loop. */
class PartyPresenceIntervalTest {
	@Test void successfulRosterReadWaitsForTheNextHint() throws Exception {
		var presence = new PartyLocalPresence();
		presence.select("network/party");
		var schedule = schedule(presence);
		var initial = schedule.begin(0L);
		assertNotNull(initial);
		schedule.complete(initial, false, 1L, 0L);
		for (long now : new long[]{30_000L, 300_000L, 86_400_000L}) {
			assertNull(schedule.begin(now), "idle time must not trigger a roster read");
		}
		presence.request();
		assertNotNull(schedule.begin(86_400_000L));
	}

	@Test void partyChangeInvalidatesAnInFlightRosterRead() throws Exception {
		var presence = new PartyLocalPresence();
		presence.select("first-party");
		var schedule = schedule(presence);
		var oldRead = schedule.begin(0L);
		presence.select("second-party");
		schedule.complete(oldRead, true, 1L, 60_000L);
		assertNotNull(schedule.begin(1L), "an old failure must not delay the new party's read");
	}

	private static PushRefreshSchedule schedule(PartyLocalPresence presence) throws Exception {
		var field = PartyLocalPresence.class.getDeclaredField("refreshes");
		field.setAccessible(true);
		return (PushRefreshSchedule)field.get(presence);
	}
}
