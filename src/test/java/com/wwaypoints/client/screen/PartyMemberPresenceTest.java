package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PartyMemberPresenceTest {
	@Test
	void countdownRoundsUpAndStopsAtZero() {
		assertEquals("", PartyMemberPresence.offlineLabel(0L, 1_000L));
		assertEquals("Offline [5m 0s]", PartyMemberPresence.offlineLabel(301_000L, 1_000L));
		assertEquals("Offline [4m 59s]", PartyMemberPresence.offlineLabel(301_000L, 2_000L));
		assertEquals("Offline [0m 0s]", PartyMemberPresence.offlineLabel(1_000L, 2_000L));
	}

	@Test
	void liveBackendPresenceOverridesOnlyUnconfirmedOfflinePrivacyStatus() {
		assertEquals(0L, PartyMemberPresence.visibleOfflineUntil(301_000L, false, true));
		assertEquals(301_000L, PartyMemberPresence.visibleOfflineUntil(301_000L, false, false));
		assertEquals(301_000L, PartyMemberPresence.visibleOfflineUntil(301_000L, true, true));
	}

	@Test
	void faceTooltipSeparatesConnectionAndEntitlement() {
		assertEquals(java.util.List.of("wWaypoints not connected"),
			PartyMemberPresence.tooltip(false, false, false).stream().map(value -> value.getString()).toList());
		assertEquals(java.util.List.of("wWaypoints Connected", "Free User"),
			PartyMemberPresence.tooltip(true, true, false).stream().map(value -> value.getString()).toList());
		assertEquals(java.util.List.of("wWaypoints Connected", "Patreon Active"),
			PartyMemberPresence.tooltip(true, true, true).stream().map(value -> value.getString()).toList());
	}
}
