package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HopliteOutgoingInvitationsTest {
	@Test void disappearanceWaitsForAReadStartedAfterTheSnapshot() {
		var invitations = new HopliteOutgoingInvitations();
		invitations.selectParty("party");
		assertFalse(invitations.snapshot(Map.of("party", Set.of("guest", "other")), Set.of(), 4));
		assertTrue(invitations.snapshot(Map.of("party", Set.of("other")), Set.of(), 4));
		assertEquals(Set.of("guest", "other"), invitations.pendingRecipients());
		assertTrue(invitations.membershipObserved("party", Set.of(), 4).isEmpty(), "A pending pre-event read cannot prove absence");
		assertEquals(Set.of("guest"), invitations.membershipObserved("party", Set.of(), 5));
		assertEquals(Set.of("other"), invitations.pendingRecipients());
		assertTrue(invitations.membershipObserved("party", Set.of(), 6).isEmpty(), "Each disappeared invitation reopens only once");
	}

	@Test void acceptedMembershipPreventsReinvitationWhenInboxCompletesFirst() {
		var invitations = new HopliteOutgoingInvitations();
		invitations.selectParty("party");
		invitations.snapshot(Map.of("party", Set.of("guest")), Set.of(), 2);
		assertTrue(invitations.snapshot(Map.of(), Set.of(), 2));
		assertTrue(invitations.membershipObserved("party", Set.of("guest"), 3).isEmpty());
		assertTrue(invitations.pendingRecipients().isEmpty());
	}

	@Test void alreadyAcceptedMembersNeedNoAdditionalReadAndUnknownAbsenceCreatesNoDemand() {
		var invitations = new HopliteOutgoingInvitations();
		invitations.selectParty("party");
		assertFalse(invitations.snapshot(Map.of(), Set.of(), 1));
		assertFalse(invitations.snapshot(Map.of("party", Set.of("guest")), Set.of(), 1));
		assertFalse(invitations.snapshot(Map.of(), Set.of("guest"), 2));
		assertTrue(invitations.pendingRecipients().isEmpty());
		assertTrue(invitations.membershipObserved("party", Set.of(), 3).isEmpty());
	}

	@Test void partyChangesAndReappearingInvitationsCancelOldDisappearance() {
		var invitations = new HopliteOutgoingInvitations();
		invitations.selectParty("party");
		invitations.snapshot(Map.of("party", Set.of("guest")), Set.of(), 1);
		invitations.snapshot(Map.of(), Set.of(), 2);
		invitations.snapshot(Map.of("party", Set.of("guest")), Set.of(), 3);
		assertTrue(invitations.membershipObserved("party", Set.of(), 4).isEmpty());
		invitations.selectParty("new party");
		assertTrue(invitations.membershipObserved("party", Set.of(), 5).isEmpty());
		assertTrue(invitations.pendingRecipients().isEmpty());
	}

	@Test void snapshotBeforeInitialPartyReadStillProtectsThePendingInvite() {
		var invitations = new HopliteOutgoingInvitations();
		assertFalse(invitations.snapshot(Map.of("party", Set.of("guest")), Set.of(), 1));
		invitations.selectParty("party");
		assertEquals(Set.of("guest"), invitations.pendingRecipients());
	}
}
