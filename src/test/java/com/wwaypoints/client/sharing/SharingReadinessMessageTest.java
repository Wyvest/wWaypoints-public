package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SharingReadinessMessageTest {
	@Test
	void worldEligibilityFailuresGiveTheSameRecoveryForInvitesAndFolderCreation() {
		for (String code : new String[]{"player_not_in_world", "member_not_in_world"}) {
			var error = new SharingApiClient.SharingApiException(409, code);
			assertEquals("Player unavailable in this world. Refresh the player list and retry.",
				SharingFailureMessages.message(new CompletionException(error)));
		}
	}
}
