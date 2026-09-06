package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SharingPlayerSuggestionsTest {
	@Test
	void excludesUnverifiedVisiblePlayersAndSelfAliases() {
		var verified = List.of(new SharingApiClient.Player("Verified", "00112233445566778899aabbccddeeff", true, true));
		var result = SharingPlayerSuggestions.merge(verified,
			List.of("Nearby", "self:CurrentNick", "CurrentNick", "Verified", "LocalUser"),
			name -> name.equalsIgnoreCase("LocalUser"));

		assertEquals(List.of("Verified"), result.stream()
			.map(WaypointSharingService.Player::username).toList());
		assertEquals(true, result.get(0).paid());
	}
	@Test
	void noVerifiedUsersMeansNoSuggestions() {
		assertEquals(List.of(), SharingPlayerSuggestions.merge(List.of(),
			List.of("Nearby"), name -> false));
	}
}
