package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingPresenceHintsTest {
	private static int accept(SharingPresenceHints hints, String fields, boolean changed) {
		return hints.accept(JsonParser.parseString("{" + fields + "}").getAsJsonObject(), changed);
	}
	private static String scopes(long network, long world) {
		return "\"presence_network\":" + network + ",\"presence_world\":" + world;
	}
	@Test void worldOnlyChurnRetainsDiscoveryWithoutPartyRosterReads() {
		var hints = new SharingPresenceHints();
		assertEquals(SharingLiveConnection.PRESENCE, accept(hints, scopes(20, 30), true));
		assertEquals(SharingLiveConnection.WORLD_PRESENCE, accept(hints, scopes(20, 29), true));
		assertEquals(0, accept(hints, scopes(20, 29), false));
		assertEquals(SharingLiveConnection.PRESENCE, accept(hints, scopes(19, 29), true));
	}
	@Test void oldBackendsPartialAndMalformedScopeFieldsFallBackConservatively() {
		for (String invalid : new String[] {"", "\"presence_network\":20", "\"presence_world\":30",
			"\"presence_network\":20,\"presence_world\":null", "\"presence_network\":\"20\",\"presence_world\":30",
			"\"presence_network\":20.5,\"presence_world\":30", "\"presence_network\":-1,\"presence_world\":30",
			"\"presence_network\":9223372036854775808,\"presence_world\":30"}) {
			var hints = new SharingPresenceHints();
			accept(hints, scopes(20, 30), true);
			assertEquals(SharingLiveConnection.PRESENCE, accept(hints, invalid, true), invalid);
			assertEquals(SharingLiveConnection.PRESENCE, accept(hints, scopes(20, 31), true), "scope recovery must refresh roster once");
		}
	}
	@Test void reconnectAndAccountResetDoNotReuseUnknownRosterBaselines() {
		var hints = new SharingPresenceHints();
		accept(hints, scopes(20, 30), true);
		assertEquals(SharingLiveConnection.WORLD_PRESENCE, accept(hints, scopes(20, 31), true));
		hints.reset();
		assertEquals(SharingLiveConnection.PRESENCE, accept(hints, scopes(20, 32), true));
	}
	@Test void contradictoryCombinedRevisionNeverSuppressesARefresh() {
		var hints = new SharingPresenceHints();
		accept(hints, scopes(20, 30), true);
		assertEquals(SharingLiveConnection.PRESENCE, accept(hints, scopes(20, 30), true));
	}
}
