package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShareRecipientFilterTest {
	@Test
	void friendsIntersectVerifiedCandidatesAndPreserveManualSelection() {
		assertEquals(List.of("Manual", "Friend"), ShareRecipientFilter.FRIENDS.apply(
			List.of("Manual", "Friend", "LobbyUser"), List.of("manual"),
			Set.of("friend", "unverifiedfriend"), Set.of("lobbyuser")));
	}

	@Test
	void lobbyDoesNotAddUnverifiedPlayers() {
		assertEquals(List.of("LobbyUser"), ShareRecipientFilter.LOBBY.apply(
			List.of("Friend", "LobbyUser"), List.of(), Set.of("friend"), Set.of("lobbyuser", "unverified")));
	}

	@Test
	void allRetainsCandidatesAndTheirOrder() {
		List<String> candidates = List.of("Manual", "Friend", "LobbyUser");
		assertEquals(candidates, ShareRecipientFilter.ALL.apply(candidates, List.of("Manual"), Set.of(), Set.of()));
	}
}
