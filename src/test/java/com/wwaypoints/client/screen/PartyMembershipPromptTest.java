package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyMembershipPromptTest {
	@Test
	void offersPowerForLocalAndPausedPartiesOnTheCurrentNetwork() {
		assertTrue(PartyMembershipPrompt.eligible(true, true, true, "access_paused"));
		assertTrue(PartyMembershipPrompt.eligible(true, true, false, "access_paused"));
	}

	@Test
	void doesNotSellMembershipForSponsoredPartiesOrConnectionProblems() {
		assertFalse(PartyMembershipPrompt.eligible(true, true, false, "active"));
		assertFalse(PartyMembershipPrompt.eligible(true, true, false, "host_offline"));
		assertFalse(PartyMembershipPrompt.eligible(true, true, false, "away"));
		assertFalse(PartyMembershipPrompt.eligible(true, false, true, "access_paused"));
		assertFalse(PartyMembershipPrompt.eligible(false, true, true, "access_paused"));
	}

	// Local-only means the backend holds no record of this party, so no status it reports can
	// clear the prompt and no amount of synchronizing will change that. Only creating the party
	// server-side clears it, which is what SharingOfferService.activateParty does for a paying
	// member. Asking for a sync instead leaves the membership screen showing "Activating party
	// sync" for a transition that was never going to arrive.
	@Test
	void aLocalOnlyPartyStaysEligibleWhateverStatusItReports() {
		for (String status : new String[] {"active", "access_paused", "host_offline", "waiting_for_host", ""}) {
			assertTrue(PartyMembershipPrompt.eligible(true, true, true, status),
				"local-only party reporting " + status + " still needs creating, not syncing");
		}
	}

	@Test
	void unpoweredDestinationRejectionOffersMembershipOnlyForAnOtherwiseValidMove() {
		String access = WaypointListMutationPolicy.PARTY_HOST_ACCESS_MESSAGE;
		assertTrue(PartyMembershipPrompt.offerForDrop(true, true, true, access));
		assertFalse(PartyMembershipPrompt.offerForDrop(false, true, true, access));
		assertFalse(PartyMembershipPrompt.offerForDrop(true, false, true, access));
		assertFalse(PartyMembershipPrompt.offerForDrop(true, true, false, access));
	}

	@Test
	void otherDropRejectionsDoNotBecomeMembershipPrompts() {
		assertFalse(PartyMembershipPrompt.offerForDrop(true, true, true, WaypointListMutationPolicy.READ_ONLY_FOLDER_MESSAGE));
		assertFalse(PartyMembershipPrompt.offerForDrop(true, true, true, WaypointListDragRules.SORTED_REORDER_MESSAGE));
		assertFalse(PartyMembershipPrompt.offerForDrop(true, true, true, "Not allowed."));
		assertFalse(PartyMembershipPrompt.offerForDrop(true, true, true, null));
	}
}
