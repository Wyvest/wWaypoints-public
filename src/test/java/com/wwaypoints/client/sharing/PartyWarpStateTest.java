package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PartyWarpStateTest {
	private static final String REQUEST = "0123456789abcdef0123456789abcdef";
	private static PartyWarpState ready(long cooldown) {
		return new PartyWarpState(true, true, true, "Leader", cooldown, REQUEST, 6_000);
	}
	@Test void unavailableCapabilitiesFailClosedForOldAndMalformedBackends() {
		assertEquals(PartyWarpState.NONE, PartyWarpState.parse(null));
		assertFalse(PartyWarpState.parse(JsonParser.parseString("{\"allowed\":true}").getAsJsonObject())
			.claimable("Leader", 0));
		var malformed = PartyWarpState.parse(JsonParser.parseString("{\"supported\":true,\"policy_ready\":true,\"allowed\":\"true\"}")
			.getAsJsonObject());
		assertFalse(malformed.allowed());
	}
	@Test void poweredPartyAndLeaderConsentAreIndependentGates() {
		assertTrue(reason(ready(0), false, true, false, true, 1_000).contains("not powered"));
		assertEquals("", reason(ready(0), true, true, true, false, 1_000));
		var denied = new PartyWarpState(true, true, false, "Leader", 0, "", 0);
		assertTrue(reason(denied, true, true, false, true, 1_000).contains("disabled"));
		assertEquals("", reason(ready(0), true, true, false, false, 1_000));
	}
	@Test void cooldownUsesSharedServerDeadlineOnlyForMembers() {
		assertEquals("", reason(ready(16_000), true, true, true, true, 1_001));
		assertTrue(reason(ready(16_000), true, true, false, true, 15_999).contains("1s"));
		assertEquals("", reason(ready(16_000), true, true, false, true, 16_000));
	}
	@Test void leaderDirectActionNeedsConfirmedLeadershipButNoRelayCapabilityOrConsent() {
		assertEquals("", reason(PartyWarpState.NONE, true, true, true, false, 1_000));
		assertTrue(reason(ready(0), true, false, true, true, 1_000).contains("confirmed"));
		assertTrue(reason(ready(0), false, true, true, true, 1_000).contains("not powered"));
		assertEquals("", ready(16_000).disabledReason(true, true, true, false, "Leader", 1_000, true));
	}
	@Test void claimRejectsExpiredRequestsChangedLeadersAndUnstructuredCommands() {
		assertTrue(ready(0).claimable("LEADER", 5_999));
		assertFalse(ready(0).claimable("Leader", 6_000));
		assertFalse(ready(0).claimable("NewLeader", 1_000));
		assertFalse(new PartyWarpState(true, true, true, "Leader", 0, "p arbitrary", 6_000)
			.claimable("Leader", 1_000));
		assertTrue(ready(0).disabledReason(true, true, false, true, "NewLeader", 1_000, false).contains("compatible"));
	}
	@Test void offlineLeaderAndPendingRequestDisableSubmission() {
		assertTrue(reason(ready(0), true, false, false, true, 1_000).contains("online"));
		assertEquals("Requesting party warp…", ready(0).disabledReason(true, true, false, true, "Leader", 1_000, true));
	}
	@Test void warpRequestBodyDoesNotCarryCommandOrTargetAccount() {
		var context = new SharingWorldContext("hoplite", "lobby", "overworld", "connection-1", java.util.List.of());
		var body = SharingApiClient.partyWarpBody(context, "party-1");
		assertEquals(java.util.Set.of("party_id", "server_key", "instance_key"), body.keySet());
		assertEquals("party-1", body.get("party_id").getAsString());
		assertEquals("connection-1", body.get("instance_key").getAsString());
	}
	private static String reason(PartyWarpState state, boolean powered, boolean connected, boolean leader, boolean allowed, long now) {
		return state.disabledReason(powered, connected, leader, allowed, "Leader", now, false);
	}
}
