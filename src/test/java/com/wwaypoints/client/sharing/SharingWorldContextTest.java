package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SharingWorldContextTest {
	@Test
	void presenceCacheTracksLocationButCoalescesPlayerVisibilityChurn() {
		SharingWorldContext original = new SharingWorldContext("server", "world", "overworld", "instance", List.of("Host"));
		for (SharingWorldContext changed : List.of(
			new SharingWorldContext("server", "world-2", "overworld", "instance", List.of("Host")),
			new SharingWorldContext("server", "world", "nether", "instance", List.of("Host")),
			new SharingWorldContext("server", "world", "overworld", "instance-2", List.of("Host")))) {
			assertNotEquals(original.presenceKey(), changed.presenceKey());
		}
		assertEquals(original.presenceKey(),
			new SharingWorldContext("server", "world", "overworld", "instance", List.of("Host", "Guest")).presenceKey());
		assertTrue(original.sameLocation(new SharingWorldContext("server", "world", "overworld", "instance", List.of("Guest"))));
		assertFalse(original.sameLocation(new SharingWorldContext("server", "world", "nether", "instance", List.of("Host"))));
		assertFalse(original.sameLocation(null));
	}

	@Test
	void partyNetworkSurvivesLobbyAndDimensionChanges() {
		SharingWorldContext original = new SharingWorldContext("hoplite.gg", "lobby-1", "overworld", "instance-1", List.of());
		assertTrue(original.sameServerNetwork(
			new SharingWorldContext("hoplite.gg", "lobby-2", "nether", "instance-2", List.of())));
		assertFalse(original.sameServerNetwork(
			new SharingWorldContext("minemen.club", "lobby-1", "overworld", "instance-1", List.of())));
		assertFalse(original.sameServerNetwork(null));
	}

	@Test
	void hopliteAliasesSharePartyNetworkWithoutChangingWorldOrPresenceIdentity() {
		SharingWorldContext original = new SharingWorldContext("alternative-1.hoplite.gg", "world", "overworld", "instance", List.of());
		SharingWorldContext alias = new SharingWorldContext("alternative-5.hoplite.gg", "world", "overworld", "instance", List.of());
		assertTrue(original.sameServerNetwork(alias));
		assertFalse(original.sameLocation(alias));
		assertNotEquals(original.presenceKey(), alias.presenceKey());
		assertEquals("alternative-1.hoplite.gg", original.serverKey());
	}
}
