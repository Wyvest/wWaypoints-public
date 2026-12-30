package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.PartySyncService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PartyMemberActionTest {
	@Test void theAnswerOnlyCountsForTheSamePartyStillOwned() {
		assertTrue(PartyMemberAction.stillApplies(party("p", "folder", true), party("p", "folder", true)));
		assertFalse(PartyMemberAction.stillApplies(party("p", "folder", true), party("p", "folder", false)), "no longer the leader");
		assertFalse(PartyMemberAction.stillApplies(party("p", "folder", true), party("q", "folder", true)), "another party");
		assertFalse(PartyMemberAction.stillApplies(party("p", "folder", true), party("p", "other", true)), "another folder");
		assertFalse(PartyMemberAction.stillApplies(party("p", "folder", true), party("p", null, true)), "the folder is gone");
	}

	@Test void theQuestionsKeepTheirWords() {
		assertEquals("Remove: Friend", PartyMemberAction.REMOVE.title("Friend"));
		assertEquals("Cancel Invite: Friend", PartyMemberAction.CANCEL_INVITE.title("Friend"));
		assertEquals("Transfer: Friend", PartyMemberAction.TRANSFER.title("Friend"));
	}

	private static PartySyncService.Info party(String id, String folder, boolean owned) {
		return new PartySyncService.Info(id, "Host", owned, List.of("Friend"), "active", 0L, folder,
			false, true, true, Map.of(), Map.of());
	}
}
