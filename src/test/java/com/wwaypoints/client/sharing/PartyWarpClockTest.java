package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PartyWarpClockTest {
	private static final String REQUEST = "0123456789abcdef0123456789abcdef";
	private static PartyWarpState pending(long now) {
		return new PartyWarpState(true, true, true, "Leader", now + 15_000, REQUEST, now + 5_000);
	}

	@Test void leaderCanClaimWithClientClockAheadOrBehindServer() {
		long server = 1_000_000;
		for (long skew : new long[] {-3_600_000, -6_000, 6_000, 3_600_000}) {
			long start = server + skew;
			var state = new PartyWarpClock(server, start, start + 200).localize(pending(server));
			assertTrue(state.claimable("Leader", start + 200));
			assertEquals(start + 4_001, state.requestExpiresAt());
			assertEquals(start + 15_200, state.cooldownUntil());
		}
	}

	@Test void elapsedRequestAndCachedBodyDoNotReceiveFreshLifetime() {
		long server = 1_000_000;
		var old = pending(server);
		var slow = new PartyWarpClock(server, server + 6_000, server + 12_000).localize(old);
		assertFalse(slow.claimable("Leader", server + 12_000));
		// A 304 reuses the body, but maps its original absolute deadline with the new Date.
		var cached = new PartyWarpClock(server + 8_000, server + 14_000, server + 14_100).localize(old);
		assertFalse(cached.claimable("Leader", server + 14_100));
		assertEquals(server + 10_001, cached.requestExpiresAt());
	}

	@Test void invalidDatePreservesFallbackAndMissingDeadlinesStayAbsent() {
		assertEquals(pending(1_000), PartyWarpClock.from("bad", 10, 20).localize(pending(1_000)));
		assertEquals(PartyWarpState.NONE, new PartyWarpClock(1_000, 7_000, 7_100).localize(PartyWarpState.NONE));
		assertEquals(0, PartyWarpClock.from("Thu, 01 Jan 1970 00:00:01 GMT", 7_000, 7_100)
			.localize(PartyWarpState.NONE).requestExpiresAt());
	}

	@Test void partyReadsUseTheSameClockMappingAsWarpActionResponses() {
		var json = com.google.gson.JsonParser.parseString("""
			{"owner":"Leader","warp":{"supported":true,"policy_ready":true,"allowed":true,
			"leader_username":"Leader","request_id":"0123456789abcdef0123456789abcdef",
			"request_expires_at_epoch_ms":1005000,"cooldown_until_epoch_ms":1015000}}
			""").getAsJsonObject();
		var clock = new PartyWarpClock(1_000_000, 1_006_000, 1_006_200);
		var party = SharingApiClient.parseParty(json, java.util.Map.of(), clock);
		assertTrue(party.warp().claimable("Leader", 1_006_200));
		assertEquals(clock.localize(pending(1_000_000)), party.warp());
	}
}
