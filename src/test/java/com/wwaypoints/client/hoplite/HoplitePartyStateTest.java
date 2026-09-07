package com.wwaypoints.client.hoplite;

import com.wwaypoints.client.sharing.PartySyncService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HoplitePartyStateTest {
	@Test
	void onlyActiveSponsoredCoordinationEnablesBackendPartyCalls() {
		var freeLocalLeader = new PartySyncService.Info(
			"local", "FreeLeader", true, List.of("Member"), "access_paused", 0L, "folder",
			true, false, true, false, Map.of(), Map.of(), false, true);
		var pausedCoordinator = new PartySyncService.Info(
			"party", "FreeLeader", true, List.of("Member"), "access_paused", 0L, "folder",
			true, false, true, false, Map.of(), Map.of(), true, false);
		var sponsoredCoordinator = new PartySyncService.Info(
			"party", "PaidLeader", true, List.of("Member"), "active", 0L, "folder",
			true, true, true, true, Map.of(), Map.of(), true, false);

		assertFalse(HoplitePartyIntegration.backendPartyCallsAvailable(freeLocalLeader));
		assertFalse(HoplitePartyIntegration.backendPartyCallsAvailable(pausedCoordinator));
		assertTrue(HoplitePartyIntegration.backendPartyCallsAvailable(sponsoredCoordinator));
	}

	@Test
	void onlyTheConfirmedLeaderGetsPartyFolderInviteControls() {
		assertTrue(HoplitePartyIntegration.canManageInvites("wsmoothie", Set.of("wsmoothie")));
		assertFalse(HoplitePartyIntegration.canManageInvites("wsmoothie", Set.of("memberone")));
		assertFalse(HoplitePartyIntegration.canManageInvites("", Set.of("wsmoothie")));
	}

	@Test
	void verifiesOnlyCommandsWhoseOutcomeCanChangeTheRoster() {
		assertTrue(HoplitePartyState.requiresRosterVerification("party disband"));
		assertTrue(HoplitePartyState.requiresRosterVerification("/p leave"));
		assertTrue(HoplitePartyState.requiresRosterVerification("party kick MemberOne"));
		assertTrue(HoplitePartyState.requiresRosterVerification("party promote MemberOne"));
		assertFalse(HoplitePartyState.requiresRosterVerification("party list 1"));
		assertFalse(HoplitePartyState.requiresRosterVerification("party invite MemberOne"));
		assertFalse(HoplitePartyState.requiresRosterVerification("friend list 1"));
	}

	@Test
	void identifiesOnlyExplicitLeaderPromotionAsTransferEvidence() {
		assertTrue(HoplitePartyState.confirmsLeaderPromotion("NewLeader has been promoted to the party leader!"));
		assertEquals("newleader", HoplitePartyState.promotedLeader("NewLeader has been promoted to the party leader!"));
		assertFalse(HoplitePartyState.confirmsLeaderPromotion("You are now nicked. Hover over this message for details."));
		assertEquals("", HoplitePartyState.promotedLeader("You are now nicked. Hover over this message for details."));
	}
	@Test
	void authoritativeRosterAndMembershipEvents() {
		var state = hosted();
		state.acceptSystemMessage("\u00a7aMemberOne has joined the party!", "wSmoothie");
		assertEquals(Set.of("wsmoothie", "memberone"), state.members());
		state.acceptSystemMessage("MemberOne was kicked from the party!", "wSmoothie");
		assertEquals(Set.of("wsmoothie"), state.members());
		state.acceptSystemMessage("MemberOne has joined the party!", "wSmoothie");
		state.acceptSystemMessage("MemberOne has left the party!", "wSmoothie");
		assertEquals(Set.of("wsmoothie"), state.members());
		assertEquals("wsmoothie", state.leader());
	}

	@Test
	void joinChatCanEstablishTheLocalHostWithoutOpeningThePartyMenu() {
		var state = new HoplitePartyState();
		state.acceptSystemMessage("MemberOne has joined the party!", "MemberOne");
		state.confirmLocalLeadership("MemberOne", Set.of("memberone"), "MemberOne");

		assertTrue(state.known());
		assertEquals("memberone", state.leader());
		assertEquals(Set.of("memberone"), state.members());
		assertEquals("wsmoothie", HoplitePartyState.invitedPlayer(
			"wSmoothie has been invited to your party!"));
		assertEquals("wsmoothie", HoplitePartyState.invitedPlayer(
			"You invited wSmoothie to the party!"));
	}

	@Test
	void acceptedMemberJoinDoesNotClaimLeadership() {
		var state = new HoplitePartyState();
		state.acceptSystemMessage("You accepted MemberOne's party invite!", "wSmoothie");
		state.acceptSystemMessage("wSmoothie has joined the party!", "wSmoothie");
		state.confirmLocalLeadership("wSmoothie", Set.of("wsmoothie"), "wSmoothie");

		assertEquals("", state.leader());
		assertEquals("memberone", state.acceptedInviter());
	}

	@Test
	void parsesDecoratedMultilineAcceptBroadcast() {
		var state = new HoplitePartyState();
		state.acceptSystemMessage("\ue233\n\ue214 You accepted \ue226 wSmoothie's party invite!\n\ue233", "MemberOne");

		assertTrue(state.known());
		assertEquals("wsmoothie", state.acceptedInviter());
		assertEquals(Set.of("wsmoothie", "memberone"), state.members());
	}

	@Test
	void invitingAndAcceptingNeverInventLeadership() {
		var state = new HoplitePartyState();
		state.acceptSystemMessage("You invited MemberOne to the party!", "wSmoothie");
		assertFalse(state.known());
		state.acceptSystemMessage("You accepted MemberOne's party invite!", "wSmoothie");
		assertTrue(state.known());
		assertEquals("", state.leader());
		assertEquals("memberone", state.acceptedInviter());
		assertEquals(Set.of("wsmoothie", "memberone"), state.members());
		state.acceptPartyRoster(List.of(new HoplitePartyState.Member("MemberOne", true),
			new HoplitePartyState.Member("wSmoothie", false)));
		assertEquals("memberone", state.acceptedInviter());
	}

	@Test
	void leadershipTransferAndRejection() {
		var state = hosted();
		state.acceptSystemMessage("MemberOne has been promoted to the party leader!", "wSmoothie");
		assertEquals("memberone", state.leader());
		state.acceptSystemMessage("You are not the leader of this party!", "wSmoothie");
		assertEquals("", state.leader());
		assertEquals(Set.of("wsmoothie", "memberone"), state.members());
	}

	@Test
	void explicitDeparturesClearRoster() {
		for (String message : List.of("You have left the party!", "You are not in a party!",
			"wSmoothie was kicked from the party!")) {
			var state = hosted();
			state.acceptSystemMessage(message, "wSmoothie");
			assertTrue(state.known());
			assertTrue(state.members().isEmpty());
			assertEquals("", state.leader());
		}
	}

	@Test
	void disbandMessageClearsRoster() {
		var state = hosted();
		state.acceptSystemMessage("wSmoothie has disbanded the party!", "wSmoothie");
		assertTrue(state.known());
		assertTrue(state.members().isEmpty());
		assertEquals("", state.leader());
		assertTrue(HoplitePartyState.confirmsPartyEnded("wSmoothie has disbanded the party!"));
		assertTrue(HoplitePartyState.confirmsPartyEnded("You have left the party!"));
		assertFalse(HoplitePartyState.confirmsPartyEnded("MemberOne has left the party!"));
	}

	@Test
	void unrelatedMessagesDoNotCauseDestructiveChanges() {
		var state = hosted();
		for (String message : List.of("[Player] You have left the party!", "Party disbanded!",
			"You have left the party! trailing text", "hello MemberOne has joined the party!")) {
			state.acceptSystemMessage(message, "wSmoothie");
		}
		assertEquals("wsmoothie", state.leader());
		assertEquals(Set.of("wsmoothie"), state.members());
	}

	@Test
	void rosterReplacesStaleMembersAndRequiresUnambiguousLeader() {
		var state = hosted();
		state.acceptPartyRoster(List.of(new HoplitePartyState.Member("MemberOne", true)));
		assertEquals(Set.of("memberone"), state.members());
		assertEquals("memberone", state.leader());
		state.acceptPartyRoster(List.of(new HoplitePartyState.Member("MemberOne", true),
			new HoplitePartyState.Member("wSmoothie", true)));
		assertEquals("", state.leader());
		state.reset();
		assertFalse(state.known());
		assertTrue(state.members().isEmpty());
	}

	@Test
	void emptyAuthoritativeRosterConfirmsPartyEnded() {
		var state = hosted();
		state.acceptSystemMessage("Party members are now allowed to invite players to the party!", "wSmoothie");
		state.acceptPartyRoster(List.of());
		assertFalse(state.allInviteEnabled());
		assertTrue(state.known());
		assertTrue(state.members().isEmpty());
		assertEquals("", state.leader());
	}

	@Test
	void onlyAllInviteMessagesGrantMemberInvites() {
		var state = new HoplitePartyState();
		state.acceptPartyRoster(List.of(
			new HoplitePartyState.Member("wSmoothie", true),
			new HoplitePartyState.Member("MemberOne", false)));
		assertTrue(state.canInvite(Set.of("wsmoothie")));
		assertFalse(state.canInvite(Set.of("memberone")));

		state.acceptSystemMessage("Party members can now invite players!", "MemberOne");
		assertTrue(state.allInviteEnabled());
		assertTrue(state.canInvite(Set.of("memberone")));

		state.acceptSystemMessage("Party members can no longer invite players!", "MemberOne");
		assertFalse(state.canInvite(Set.of("memberone")));
		state.acceptSystemMessage("Invite Player", "MemberOne");
		assertFalse(state.canInvite(Set.of("memberone")));
		assertFalse(state.canInvite(Set.of("someoneelse")));
	}

	@Test
	void broadcastAllInviteMessagesAreRecognized() {
		var state = hosted();
		state.acceptSystemMessage("Party members are now allowed to invite players", "wSmoothie");
		assertTrue(state.allInviteEnabled());
		state.acceptSystemMessage("Party members are no longer allowed to invite", "wSmoothie");
		assertFalse(state.allInviteEnabled());
		state.acceptSystemMessage("Party members are now allowed to invite", "wSmoothie");
		assertTrue(state.allInviteEnabled());
		state.acceptSystemMessage("Party members can no longer invite players!", "wSmoothie");
		assertFalse(state.allInviteEnabled());
		state.reset();
		assertFalse(state.allInviteEnabled());
	}

	@Test
	void allInviteCommandsDoNotGrantPermissionBeforeServerConfirmation() {
		var state = hosted();
		state.acceptPartyRoster(List.of(new HoplitePartyState.Member("wSmoothie", true),
			new HoplitePartyState.Member("MemberOne", false)));
		state.acceptSystemMessage("/p allinvite enabled", "MemberOne");
		assertFalse(state.allInviteEnabled());
		assertFalse(state.canInvite(Set.of("memberone")));
		state.acceptSystemMessage("\ue214 Party members are now allowed to invite players\nto the party!", "MemberOne");
		assertTrue(state.canInvite(Set.of("memberone")));
	}

	@Test
	void partyRosterPreservesDisplayNames() {
		var state = new HoplitePartyState();
		state.acceptPartyRoster(List.of(new HoplitePartyState.Member("wSmoothie", true),
			new HoplitePartyState.Member("MemberOne", false)));
		assertEquals(List.of("wSmoothie", "MemberOne"), state.memberNames());
	}

	@Test
	void disconnectNoticeStartsFiveMinuteDeadlineAndReconnectClearsIt() {
		var state = hosted();
		state.acceptSystemMessage("wSmoothie has disconnected from the network!", "MemberOne", 1_000L);
		assertEquals(301_000L, state.offlineUntil("WSMOOTHIE"));
		assertTrue(state.disconnectConfirmed("wSmoothie"));
		state.acceptSystemMessage("wSmoothie has rejoined the network!", "MemberOne", 2_000L);
		assertEquals(0L, state.offlineUntil("wSmoothie"));
		assertFalse(state.disconnectConfirmed("wSmoothie"));
	}

	@Test
	void friendOnlineNoticeClearsDeadlineBeforeTheNextDisconnectRestartsIt() {
		var state = hosted();
		state.acceptSystemMessage("MemberOne has disconnected from the network!", "wSmoothie", 1_000L);
		assertEquals(301_000L, state.offlineUntil("MemberOne"));

		state.acceptSystemMessage("Your friend MemberOne is now Online.", "wSmoothie", 2_000L);
		assertEquals(0L, state.offlineUntil("MemberOne"));
		assertFalse(state.disconnectConfirmed("MemberOne"));

		state.acceptSystemMessage("MemberOne has disconnected from the network!", "wSmoothie", 3_000L);
		assertEquals(303_000L, state.offlineUntil("MemberOne"));
		assertTrue(state.disconnectConfirmed("MemberOne"));
	}

	@Test
	void repeatedConfirmedDisconnectRenewsAStaleDeadline() {
		var state = hosted();
		state.acceptSystemMessage("MemberOne has disconnected from the network!", "wSmoothie", 1_000L);
		state.acceptSystemMessage("MemberOne has disconnected from the network!", "wSmoothie", 121_000L);

		assertEquals(421_000L, state.offlineUntil("MemberOne"));
	}

	@Test
	void offlinePartyListEntryStartsDeadlineWhileOnlineEntryClearsIt() {
		var state = hosted();
		state.acceptPartyRoster(List.of(new HoplitePartyState.Member("wSmoothie", true, false)));
		assertTrue(state.offlineUntil("wSmoothie") > System.currentTimeMillis());
		assertFalse(state.disconnectConfirmed("wSmoothie"));
		state.acceptPartyRoster(List.of(new HoplitePartyState.Member("wSmoothie", true, true)));
		assertEquals(0L, state.offlineUntil("wSmoothie"));
	}

	@Test
	void extractsNamesWithoutRankCrownOrNickSuffix() {
		assertEquals("wSmoothie", HoplitePartyState.username("\u00a7d\ue311 \ue123 wSmoothie (Nicked)"));
		assertEquals("MemberOne", HoplitePartyState.username("[VIP] MemberOne"));
		assertEquals("", HoplitePartyState.username("Party Settings"));
		assertEquals("a b", HoplitePartyState.normalize(" \u00a7ca\ue311\t  b "));
	}

	private static HoplitePartyState hosted() {
		var state = new HoplitePartyState();
		state.acceptPartyRoster(List.of(new HoplitePartyState.Member("wSmoothie", true)));
		return state;
	}
}
