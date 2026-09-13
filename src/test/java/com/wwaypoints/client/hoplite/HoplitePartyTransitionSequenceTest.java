package com.wwaypoints.client.hoplite;

import com.wwaypoints.client.util.LocalPlayerIdentity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises successive native observations through the production reconciliation rules. */
class HoplitePartyTransitionSequenceTest {
	@Test
	void paidMemberCreatingForFreeLeaderInvitesLeaderWhoCanAcceptOwnSenderIdentity() {
		var state = roster("FreeLeader", "PaidAccount");
		assertTrue(HoplitePartyRosterSync.canCreateParty(state.leader(), state.members(), "PaidAccount", true));
		assertEquals(List.of("freeleader"), HoplitePartyRosterSync.initialFolderInvitees(state.leader(), "PaidAccount"));
		// The logical host is the backend invitation sender, even when a paid guest created it.
		assertTrue(HoplitePartyRosterSync.invitationOwnerMatches("FreeLeader", state.leader(), 1, true));
		assertEquals(List.of(), HoplitePartyRosterSync.initialFolderInvitees("PaidAccount", "PAIDACCOUNT"));
		String selfLeader = LocalPlayerIdentity.canonicalSelf("PaidNick", "PaidAccount", Set.of("paidnick", "paidaccount"));
		assertEquals(List.of(), HoplitePartyRosterSync.initialFolderInvitees(selfLeader, "PaidAccount"));
	}
	@Test
	void unnickAfterPromotionCannotReinterpretFormerSelfAsAnotherLeader() {
		var state = roster("FreeLeader", "PaidNick");
		state.acceptSystemMessage("PaidNick has been promoted to the party", "PaidAccount");
		assertEquals("paidnick", state.leader());
		state.acceptSystemMessage("You are no longer nicked.", "PaidAccount");
		assertFalse(state.known());
		assertEquals("", state.leader());
		assertFalse(state.members().isEmpty(), "Identity changes are not party departures");
		assertFalse(state.canInvite(Set.of("paidaccount")));
		assertFalse(HoplitePartyRosterSync.confirmedTransferAway(state.leader(), "PaidAccount", "PaidNick"));
		state.acceptPartyRoster(parsed("PaidAccount (Leader)", "FreeLeader"));
		assertTrue(state.known());
		assertEquals(Set.of("paidaccount", "freeleader"), state.members());
		assertTrue(state.canInvite(Set.of("paidaccount")));
		assertFalse(HoplitePartyRosterSync.confirmedTransferAway(state.leader(), "PaidAccount", "PaidNick"));
	}

	@Test
	void ownNickConfirmationRequiresFreshRosterButPlayerChatCannotInvalidateLeadership() {
		var state = roster("PaidAccount", "FreeLeader");
		String nick = "You are now nicked. Hover over this message for details.";
		for (String unrelated : List.of("Player: " + nick, "[Player] You are no longer nicked.",
			"You are no longer nicked. trailing text")) {
			assertFalse(HoplitePartyState.confirmsLocalIdentityChange(unrelated));
			state.acceptSystemMessage(unrelated, "PaidAccount");
			assertTrue(state.known());
			assertEquals("paidaccount", state.leader());
		}
		state.acceptSystemMessage("\u00a7a\ue214 " + nick, "PaidAccount");
		assertFalse(state.known());
		assertEquals("", state.leader());
		state.acceptPartyRoster(parsed("NewNick (Leader)", "FreeLeader"));
		assertTrue(state.canInvite(Set.of("paidaccount", "newnick")));
	}

	@Test
	void transferCompletedByAnotherClientConsumesOnlyMatchingPromotionEvidence() {
		String promoted = LocalPlayerIdentity.canonicalSelf("PaidNick", "PaidAccount",
			Set.of("paidaccount", "paidnick"));
		assertTrue(HoplitePartyIntegration.promotionReconciled(promoted, "PaidAccount", "PAIDACCOUNT"));
		assertFalse(HoplitePartyIntegration.promotionReconciled(promoted, "PaidAccount", "FreeLeader"));
		assertFalse(HoplitePartyIntegration.promotionReconciled(promoted, "FreeLeader", "PaidAccount"));
		assertFalse(HoplitePartyIntegration.promotionReconciled("", "", ""));
	}
	@Test
	void nickedPromotionThenUnnickKeepsOneAcceptedAccountAndRestoresLeadership() {
		var state = roster("FreeLeader", "PaidNick");
		state.acceptSystemMessage("PaidNick has been promoted to the party", "FreeLeader");
		state.acceptSystemMessage("leader!", "FreeLeader");
		assertEquals("paidnick", state.leader());
		var canonical = HoplitePartyRosterSync.reconcileAcceptedAliases(state.members(), "FreeLeader",
			List.of("PaidAccount"), name -> name.equals("paidnick") ? "PaidAccount" : name);
		assertEquals(Set.of("freeleader", "paidaccount"), canonical);
		assertTrue(HoplitePartyRosterSync.staleFolderMember(canonical, "FreeLeader",
			List.of("PaidAccount"), true).isEmpty());
		assertTrue(HoplitePartyRosterSync.shouldRepairFolderLeadership("PaidAccount", Set.of("freeleader"),
			"FreeLeader", List.of("PaidAccount"), true, true));

		state.acceptPartyRoster(parsed("PaidAccount (Leader)", "FreeLeader"));
		assertEquals(Set.of("paidaccount", "freeleader"), state.members());
		assertEquals("paidaccount", state.leader());
		assertTrue(HoplitePartyRosterSync.missingFolderMember(state.members(), "FreeLeader",
			List.of("PaidAccount"), Map.of(), 100_000L, 1_000L).isEmpty());
		state.acceptSystemMessage("FreeLeader has been promoted to the party leader!", "FreeLeader");
		assertEquals("freeleader", state.leader());
		assertTrue(state.canInvite(Set.of("freeleader")));
	}

	@Test
	void pausedOldOwnershipWaitsForRosterThenStopsRecoveringAfterOwnershipCatchesUp() {
		var state = roster("FreeLeader", "PaidAccount");
		var authority = new HoplitePartyRosterAuthority();
		authority.observed(1_000L);
		state.acceptSystemMessage("PaidAccount has been promoted to the party", "FreeLeader");
		authority.invalidate();
		assertFalse(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "access_paused",
			authority.fresh(2_000L), state.leader(), "FreeLeader"));
		state.acceptPartyRoster(parsed("PaidAccount (Leader)", "FreeLeader"));
		authority.observed(3_000L);
		assertTrue(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "access_paused",
			authority.fresh(3_001L), state.leader(), "FreeLeader"));
		assertFalse(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "access_paused",
			authority.fresh(3_002L), state.leader(), "PaidAccount"));
		assertFalse(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "active",
			authority.fresh(3_003L), state.leader(), "FreeLeader"));
	}

	@Test
	void nicknameChangeWithoutAliasResolutionCannotRemoveAcceptedMember() {
		var state = roster("FreeLeader", "PaidAccount");
		state.acceptPartyRoster(parsed("FreeLeader (Leader)", "NewNick (Offline)"));
		boolean unresolved = HoplitePartyRosterSync.hasUnresolvedAliases(state.members(), "FreeLeader",
			List.of("PaidAccount"));
		assertTrue(unresolved);
		assertTrue(HoplitePartyRosterSync.staleFolderMember(state.members(), "FreeLeader",
			List.of("PaidAccount"), !unresolved).isEmpty());
		var resolved = HoplitePartyRosterSync.reconcileAcceptedAliases(state.members(), "FreeLeader",
			List.of("PaidAccount"), name -> name.equals("newnick") ? "PaidAccount" : name);
		assertFalse(HoplitePartyRosterSync.hasUnresolvedAliases(resolved, "FreeLeader", List.of("PaidAccount")));
		assertTrue(HoplitePartyRosterSync.staleFolderMember(resolved, "FreeLeader",
			List.of("PaidAccount"), true).isEmpty());
		assertEquals(0L, state.offlineUntil("NewNick"));
	}

	@Test
	void selfNicknameCanonicalizationDoesNotGrantAnUnconfirmedInviteRecipientLeadership() {
		var state = new HoplitePartyState();
		var aliases = Set.of("paidaccount", "paidnick");
		state.acceptSystemMessage("You accepted FreeLeader's party invite!", "PaidNick");
		state.acceptSystemMessage("PaidNick has joined the party!", "PaidNick");
		state.confirmLocalLeadership("PaidNick", aliases, "PaidAccount");
		assertEquals("", state.leader());
		assertFalse(state.canInvite(aliases));
		state.acceptPartyRoster(parsed("FreeLeader (Leader)", "PaidNick"));
		var canonical = HoplitePartyRosterSync.canonicalRoster(state.members(), aliases, "PaidAccount");
		assertTrue(HoplitePartyRosterSync.canCreateParty(state.leader(), canonical, "PaidAccount", true));
		assertFalse(state.canInvite(aliases));
		state.acceptSystemMessage("PaidNick has been promoted to the party", "PaidNick");
		assertEquals("PaidAccount", LocalPlayerIdentity.canonicalSelf(state.leader(), "PaidAccount", aliases));
		assertTrue(state.canInvite(aliases));
	}

	@Test
	void disconnectTransferKickAndLateHeartbeatCannotResurrectFormerLeader() {
		var state = roster("FreeLeader", "PaidAccount");
		state.acceptSystemMessage("FreeLeader has disconnected from the network!", "PaidAccount", 1_000L);
		state.acceptSystemMessage("PaidAccount has been promoted to the party", "PaidAccount", 2_000L);
		state.observeConnected("FreeLeader", 500L);
		assertTrue(state.disconnectConfirmed("FreeLeader"));
		assertEquals("paidaccount", state.leader());
		state.acceptSystemMessage("FreeLeader has been kicked from the party for", "PaidAccount", 301_000L);
		state.acceptSystemMessage("being offline for too long!", "PaidAccount", 301_001L);
		state.observeConnected("FreeLeader", 302_000L);
		assertEquals(Set.of("paidaccount"), state.members());
		assertEquals("paidaccount", state.leader());
		assertEquals(0L, state.offlineUntil("FreeLeader"));
		assertTrue(HoplitePartyRosterSync.canCreateParty(state.leader(), state.members(), "PaidAccount", true));
	}

	@Test
	void disbandAndReinviteClearOldInvitePermissionsAndDisconnectEvidence() {
		var state = roster("FreeLeader", "PaidAccount");
		state.acceptSystemMessage("Party members can now invite players!", "PaidAccount");
		state.acceptSystemMessage("FreeLeader has disconnected from the network!", "PaidAccount", 1_000L);
		state.acceptSystemMessage("FreeLeader has disbanded the party!", "PaidAccount");
		assertTrue(state.members().isEmpty());
		state.acceptSystemMessage("You accepted NewLeader's party invite!", "PaidAccount");
		state.observeConnected("FreeLeader", 2_000L);
		assertEquals(Set.of("newleader", "paidaccount"), state.members());
		assertEquals("newleader", state.acceptedInviter());
		assertEquals("", state.leader());
		assertFalse(state.canInvite(Set.of("paidaccount")));
		assertEquals(0L, state.offlineUntil("FreeLeader"));
		state.acceptPartyRoster(parsed("NewLeader (Leader)", "PaidAccount"));
		assertEquals("newleader", state.leader());
		assertFalse(state.allInviteEnabled());
	}

	private static HoplitePartyState roster(String leader, String member) {
		var state = new HoplitePartyState();
		state.acceptPartyRoster(parsed(leader + " (Leader)", member));
		return state;
	}

	private static List<HoplitePartyState.Member> parsed(String... rows) {
		var parser = new HopliteChatListParser(HopliteChatListParser.Kind.PARTY);
		assertTrue(parser.accept("Party Members (" + rows.length + "/" + rows.length + " Online)"));
		for (String row : rows) assertTrue(parser.accept(row));
		assertTrue(parser.accept("Page: 1/1"));
		assertTrue(parser.complete());
		return parser.partyMembers();
	}
}
