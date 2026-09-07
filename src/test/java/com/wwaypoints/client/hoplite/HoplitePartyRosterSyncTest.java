package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HoplitePartyRosterSyncTest {
	@Test
	void repairsFolderLeadershipFromARecentAuthoritativeRoster() {
		assertTrue(HoplitePartyRosterSync.shouldRepairFolderLeadership("NewLeader", Set.of("oldleader"),
			"OldLeader", List.of("NewLeader"), true, true));
		assertFalse(HoplitePartyRosterSync.shouldRepairFolderLeadership("NewLeader", Set.of("newleader"),
			"OldLeader", List.of("NewLeader"), true, true));
		assertFalse(HoplitePartyRosterSync.shouldRepairFolderLeadership("NewLeader", Set.of("oldleader"),
			"OldLeader", List.of("NewLeader"), true, false));
		assertFalse(HoplitePartyRosterSync.shouldRepairFolderLeadership("Unknown", Set.of("oldleader"),
			"OldLeader", List.of("NewLeader"), true, true));
	}

	@Test
	void currentLeaderClaimsAnUnlinkedPartyOnlyWhenItHasNoForeignBackendMembers() {
		assertTrue(HoplitePartyRosterSync.shouldClaimCoordinatedParty("wSmoothie", Set.of("wsmoothie"),
			"OldLeader", List.of("wSmoothie"), Set.of("wsmoothie", "memberone"), true, true));
		assertFalse(HoplitePartyRosterSync.shouldClaimCoordinatedParty("wSmoothie", Set.of("wsmoothie"),
			"OldLeader", List.of("wSmoothie", "StaleMember"), Set.of("wsmoothie", "memberone"), true, true));
		assertFalse(HoplitePartyRosterSync.shouldClaimCoordinatedParty("wSmoothie", Set.of("wsmoothie"),
			"OldLeader", List.of("wSmoothie", "MemberOne"), Set.of("wsmoothie", "memberone"), true, false));
		assertFalse(HoplitePartyRosterSync.shouldClaimCoordinatedParty("wSmoothie", Set.of("memberone"),
			"OldLeader", List.of("wSmoothie", "MemberOne"), Set.of("wsmoothie", "memberone"), true, true));
	}

	@Test
	void acceptedFreeMemberGetsOnlyThreeRecoveryLookups() {
		assertTrue(HoplitePartyRosterSync.shouldRetryAcceptedParty("Leader", 0, true));
		assertTrue(HoplitePartyRosterSync.shouldRetryAcceptedParty("Leader", 2, true));
		assertFalse(HoplitePartyRosterSync.shouldRetryAcceptedParty("Leader", 3, true));
		assertFalse(HoplitePartyRosterSync.shouldRetryAcceptedParty("", 0, true));
		assertFalse(HoplitePartyRosterSync.shouldRetryAcceptedParty("Leader", 0, false));
	}
	@Test
	void nickedHostAliasCannotLookLikeAConfirmedTransferOrNewMember() {
		Set<String> roster = HoplitePartyRosterSync.canonicalRoster(
			Set.of("nickone", "memberone"), "nickone", "wSmoothie", true, false,
			Set.of("wsmoothie", "nickone"), "wSmoothie");

		assertEquals(Set.of("wsmoothie", "memberone"), roster);
		assertFalse(HoplitePartyRosterSync.confirmedTransferAway("nickone", "wSmoothie", "wSmoothie"));
		assertFalse(HoplitePartyRosterSync.confirmedTransferAway("nickone", "wSmoothie", "NewLeader"));
		assertTrue(HoplitePartyRosterSync.confirmedTransferAway("NewLeader", "wSmoothie", "NewLeader"));
	}

	@Test
	void nickedLocalProfileStillEstablishesLeadershipBeforeFolderExists() {
		Set<String> roster = HoplitePartyRosterSync.canonicalRoster(
			Set.of("nickone", "memberone"), "nickone", "", false, false,
			Set.of("wsmoothie", "nickone"), "wSmoothie");

		assertEquals(Set.of("wsmoothie", "memberone"), roster);
		assertTrue(HoplitePartyRosterSync.invitationOwnerMatches(
			"wSmoothie", "nickone", 1, true));
		assertFalse(HoplitePartyRosterSync.invitationOwnerMatches(
			"OtherOwner", "nickone", 2, true));
	}
	@Test
	void pendingInvitePreventsPrematureFolderDisband() {
		assertFalse(HoplitePartyRosterSync.shouldEnd(true, false, true));
		assertTrue(HoplitePartyRosterSync.shouldEnd(true, true, true));
		assertTrue(HoplitePartyRosterSync.shouldEnd(true, false, false));
	}

	@Test
	void authoritativeRosterFindsBothSidesOfDesync() {
		Set<String> party = new LinkedHashSet<>(List.of("wsmoothie", "memberone"));
		assertEquals("OldMember", HoplitePartyRosterSync.staleFolderMember(
			party, "wSmoothie", List.of("MemberOne", "OldMember"), true).orElseThrow());
		assertEquals("memberone", HoplitePartyRosterSync.missingFolderMember(
			party, "wSmoothie", List.of(), Map.of(), 100_000L, 60_000L).orElseThrow());
		assertTrue(HoplitePartyRosterSync.staleFolderMember(
			party, "wSmoothie", List.of("OldMember"), false).isEmpty());
	}

	@Test
	void recentInvitesAreNotDuplicated() {
		Map<String, Long> invited = new LinkedHashMap<>();
		invited.put("memberone", 90_000L);
		assertTrue(HoplitePartyRosterSync.hasRecentInvite(invited, 100_000L, 60_000L));
		assertTrue(HoplitePartyRosterSync.missingFolderMember(Set.of("memberone"), "wsmoothie",
			List.of(), invited, 100_000L, 60_000L).isEmpty());
	}

	@Test
	void acceptedInviterBridgesUntilMenuConfirmsLeader() {
		assertEquals("wSmoothie", HoplitePartyRosterSync.confirmedInvitationOwner("", "wSmoothie"));
		assertEquals("Owner", HoplitePartyRosterSync.confirmedInvitationOwner("Owner", "Inviter"));
	}
}
