package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HoplitePartyRosterSyncTest {
	@Test void canonicalAccountControlsResolveToTheConfirmedNativeNickname() {
		Set<String> nativeMembers = Set.of("memberone", "nicktwo");
		java.util.function.UnaryOperator<String> accountName = name -> name.equals("nicktwo") ? "wSmoothie" : name;
		assertEquals("nicktwo", HoplitePartyRosterSync.nativeMember("wSmoothie", nativeMembers, accountName).orElseThrow());
		assertEquals("nicktwo", HoplitePartyRosterSync.nativeMember("NickTwo", nativeMembers, accountName).orElseThrow());
		assertTrue(HoplitePartyRosterSync.nativeMember("OtherAccount", nativeMembers, accountName).isEmpty());
	}

	@Test void ambiguousOrInvalidNativeTargetsFailClosed() {
		Set<String> nativeMembers = Set.of("firstnick", "secondnick");
		assertTrue(HoplitePartyRosterSync.nativeMember("wSmoothie", nativeMembers, name -> "wSmoothie").isEmpty());
		assertTrue(HoplitePartyRosterSync.nativeMember("firstnick", nativeMembers, name -> "firstnick").isEmpty());
		assertTrue(HoplitePartyRosterSync.nativeMember("bad target", nativeMembers, name -> name).isEmpty());
		assertTrue(HoplitePartyRosterSync.nativeMember(null, nativeMembers, name -> name).isEmpty());
	}

	@Test void offlineNicknameWithoutPresenceCannotProveAcceptedAccountDeparted() {
		Set<String> roster = Set.of("host", "servernick");
		boolean unresolved = HoplitePartyRosterSync.hasUnresolvedAliases(roster, "Host", List.of("Guest"));
		assertTrue(unresolved);
		assertTrue(HoplitePartyRosterSync.staleFolderMember(roster, "Host", List.of("Guest"), !unresolved).isEmpty());
		assertEquals("Guest", HoplitePartyRosterSync.staleFolderMember(roster, "Host", List.of("Guest"),
			!unresolved, Set.of("guest")).orElseThrow());
		assertFalse(HoplitePartyRosterSync.hasUnresolvedAliases(Set.of("host"), "Host", List.of("Guest")));
		assertFalse(HoplitePartyRosterSync.hasUnresolvedAliases(Set.of("host", "guest", "vanilla"), "Host", List.of("Guest")));
	}

	@Test void acceptedRemoteNicknamesDoNotTriggerRemovalOrReinvitation() {
		var roster = HoplitePartyRosterSync.reconcileAcceptedAliases(Set.of("host", "servernick"), "Host",
			List.of("Guest"), name -> name.equals("servernick") ? "Guest" : name);
		assertEquals(Set.of("host", "guest"), roster);
		assertTrue(HoplitePartyRosterSync.staleFolderMember(roster, "Host", List.of("Guest"), true).isEmpty());
		assertTrue(HoplitePartyRosterSync.missingFolderMember(roster, "Host", List.of("Guest"), Map.of(), 100_000, 1_000).isEmpty());
	}

	@Test void aliasHintsCannotAddUnacceptedAccountsAndDoNotRewriteNativeRoster() {
		Set<String> nativeRoster = Set.of("host", "servernick");
		var roster = HoplitePartyRosterSync.reconcileAcceptedAliases(nativeRoster, "Host", List.of(),
			name -> name.equals("servernick") ? "Unaccepted" : name);
		assertEquals(nativeRoster, roster);
		assertEquals(Set.of("host", "servernick"), nativeRoster);
	}

	@Test void ownNicknameCreatesCanonicalShellAndCanActivatePaidParty() {
		Set<String> aliases = Set.of("account", "servernick");
		String leader = com.wwaypoints.client.util.LocalPlayerIdentity.canonicalSelf("ServerNick", "Account", aliases);
		var roster = HoplitePartyRosterSync.canonicalRoster(Set.of("servernick", "guest"), aliases, "Account");
		assertEquals(Set.of("account", "guest"), roster);
		assertTrue(HoplitePartyRosterSync.canCreateParty(leader, roster, "Account", true));
		assertFalse(HoplitePartyRosterSync.confirmedTransferAway(leader, "Account", "Account"));
		assertFalse(HoplitePartyRosterSync.shouldClaimCoordinatedParty(leader, aliases, "Account", List.of("Guest"), roster, true, true));
		assertEquals("Account", leader);
	}
	@Test
	void paidAccountCannotCreatePartyWithoutConfirmedLocalMembershipAndLeader() {
		assertFalse(HoplitePartyRosterSync.canCreateParty("", Set.of(), "wSmoothie", true));
		assertFalse(HoplitePartyRosterSync.canCreateParty("MemberOne", Set.of("memberone"), "wSmoothie", true));
		assertFalse(HoplitePartyRosterSync.canCreateParty("Unknown", Set.of("wsmoothie"), "wSmoothie", true));
		assertFalse(HoplitePartyRosterSync.canCreateParty("wSmoothie", Set.of("wsmoothie"), "wSmoothie", false));
		assertTrue(HoplitePartyRosterSync.canCreateParty("MemberOne", Set.of("memberone", "wsmoothie"), "wSmoothie", true));
	}

	@Test void paidCoordinatorInvitesTheFreeLogicalLeaderAfterManagedCreation() throws Exception {
		String coordinator = "wSmoothie";
		String leader = "MemberOne";
		var roster = HoplitePartyRosterSync.canonicalRoster(Set.of("memberone", "nicktwo"),
			Set.of("wsmoothie", "nicktwo"), coordinator);
		assertTrue(HoplitePartyRosterSync.canCreateParty(leader, roster, coordinator, true));
		// Managed creation initially accepts only the activating account, not the logical leader.
		assertEquals("memberone", HoplitePartyRosterSync.missingFolderMember(roster, coordinator,
			List.of(coordinator), Map.of(), 0, 0).orElseThrow());
		assertTrue(HoplitePartyRosterSync.missingFolderMember(roster, coordinator,
			List.of(coordinator, leader), Map.of(), 0, 0).isEmpty());
		String integration = java.nio.file.Files.readString(java.nio.file.Path.of(
			"src/client/java/com/wwaypoints/client/hoplite/HoplitePartyIntegration.java"));
		assertTrue(integration.contains("missingFolderMember(memberRoster, self(), info.members()"),
			"Invitation dispatch must exclude the authenticated coordinator, not the logical leader");
	}

	@Test
	void confirmedChatDepartureRemovesOnlyThatMemberWithoutAnAuthoritativeFullRoster() {
		assertEquals("wSmoothie", HoplitePartyRosterSync.staleFolderMember(Set.of("memberone"), "MemberOne",
			List.of("UnknownMember", "wSmoothie"), false, Set.of("wsmoothie")).orElseThrow());
		assertTrue(HoplitePartyRosterSync.staleFolderMember(Set.of("memberone", "wsmoothie"), "MemberOne",
			List.of("wSmoothie"), false, Set.of("wsmoothie")).isEmpty());
	}

	@Test
	void restoredPartyAdoptionMatchesAuthenticatedUsernameCase() {
		assertTrue(HoplitePartyRosterSync.containsFolderMembers(Set.of("wsmoothie", "memberone"), List.of("MemberOne")));
		assertFalse(HoplitePartyRosterSync.containsFolderMembers(Set.of("wsmoothie", "memberone"), List.of("OtherUser")));
	}

	@Test
	void stalePartyLinkRequiresAFreshRosterBeforeAdoption() {
		assertTrue(HoplitePartyRosterSync.canAdoptParty("", "new", false));
		assertFalse(HoplitePartyRosterSync.canAdoptParty("old", "new", false));
		assertTrue(HoplitePartyRosterSync.canAdoptParty("old", "new", true));
		assertFalse(HoplitePartyRosterSync.canAdoptParty("new", "new", true));
	}

	@Test
	void failedInvitationsRetryWithCappedBackoffInsteadOfPermanentSuppression() {
		assertEquals(10_000L, HoplitePartyRosterSync.invitationRetryDelay(1));
		assertEquals(20_000L, HoplitePartyRosterSync.invitationRetryDelay(2));
		assertEquals(40_000L, HoplitePartyRosterSync.invitationRetryDelay(3));
		assertEquals(60_000L, HoplitePartyRosterSync.invitationRetryDelay(100));
		long completedAt = 1_000_000L;
		long retryDelay = HoplitePartyRosterSync.invitationRetryDelay(3);
		Map<String, Long> failedInvite = Map.of("memberone", completedAt - 300_000L + retryDelay);
		assertTrue(HoplitePartyRosterSync.missingFolderMember(Set.of("memberone"), "wsmoothie",
			List.of(), failedInvite, completedAt + retryDelay - 1, 300_000L).isEmpty());
		assertEquals("othermember", HoplitePartyRosterSync.missingFolderMember(
			new LinkedHashSet<>(List.of("memberone", "othermember")), "wsmoothie",
			List.of(), failedInvite, completedAt + 1000, 300_000L).orElseThrow());
		assertEquals("memberone", HoplitePartyRosterSync.missingFolderMember(Set.of("memberone"), "wsmoothie",
			List.of(), failedInvite, completedAt + retryDelay, 300_000L).orElseThrow());
	}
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
			Set.of("nickone", "memberone"),
			Set.of("wsmoothie", "nickone"), "wSmoothie");

		assertEquals(Set.of("wsmoothie", "memberone"), roster);
		assertFalse(HoplitePartyRosterSync.confirmedTransferAway("nickone", "wSmoothie", "wSmoothie"));
		assertFalse(HoplitePartyRosterSync.confirmedTransferAway("nickone", "wSmoothie", "NewLeader"));
		assertTrue(HoplitePartyRosterSync.confirmedTransferAway("NewLeader", "wSmoothie", "NewLeader"));
	}

	@Test
	void nickedLocalProfileStillEstablishesLeadershipBeforeFolderExists() {
		Set<String> roster = HoplitePartyRosterSync.canonicalRoster(
			Set.of("nickone", "memberone"),
			Set.of("wsmoothie", "nickone"), "wSmoothie");

		assertEquals(Set.of("wsmoothie", "memberone"), roster);
		assertTrue(HoplitePartyRosterSync.invitationOwnerMatches(
			"wSmoothie", "nickone", 1, roster));
		assertFalse(HoplitePartyRosterSync.invitationOwnerMatches(
			"OtherOwner", "nickone", 2, roster));
	}

	@Test
	void theOnlyInvitationWaitingIsRefusedWhenItsSenderIsNotInThisParty() {
		Set<String> names = HoplitePartyRosterSync.partyNames(Set.of("newleader", "me"), name -> name);
		assertFalse(HoplitePartyRosterSync.invitationOwnerMatches("EarlierFriend", "NewLeader", 1, names));
		assertTrue(HoplitePartyRosterSync.invitationOwnerMatches("NewLeader", "newleader", 1, names));
		assertTrue(HoplitePartyRosterSync.invitationOwnerMatches("NewLeader", "newleader", 2, names));
		assertFalse(HoplitePartyRosterSync.invitationOwnerMatches("NewLeader", "me", 1, Set.of()),
			"Nothing but the leader counts while this player's own membership is unconfirmed");
		assertFalse(HoplitePartyRosterSync.invitationOwnerMatches(null, "NewLeader", 1, names));
	}

	@Test
	void aNickedLeaderIsAcceptedOnceTheirAccountIsProven() {
		Set<String> roster = Set.of("nickthree", "me");
		assertFalse(HoplitePartyRosterSync.invitationOwnerMatches("RealLeader", "nickthree", 1,
			HoplitePartyRosterSync.partyNames(roster, name -> name)));
		java.util.function.UnaryOperator<String> proven = name -> name.equals("nickthree") ? "RealLeader" : name;
		assertTrue(HoplitePartyRosterSync.invitationOwnerMatches("RealLeader", proven.apply("nickthree"), 1,
			HoplitePartyRosterSync.partyNames(roster, proven)));
		// A folder a paid member started for a nicked leader is hosted under the nickname itself.
		assertTrue(HoplitePartyRosterSync.invitationOwnerMatches("NickThree", proven.apply("nickthree"), 1,
			HoplitePartyRosterSync.partyNames(roster, proven)));
	}

	@Test
	void aMemberStillHostingTheFolderAfterPassingLeadershipIsAccepted() {
		Set<String> names = HoplitePartyRosterSync.partyNames(Set.of("leaderwithoutmod", "host", "me"), name -> name);
		assertTrue(HoplitePartyRosterSync.invitationOwnerMatches("Host", "leaderwithoutmod", 1, names));
		assertFalse(HoplitePartyRosterSync.invitationOwnerMatches("Host", "leaderwithoutmod", 2, names));
	}

	@Test
	void anUnidentifiedInvitationDelaysASecondFolderOnlyForItsLifetime() {
		var held = new HopliteHeldInvitation();
		assertFalse(held.holding(0));
		held.observe("invite", 1_000);
		held.observe("invite", 50_000);
		assertTrue(held.holding(60_999));
		assertFalse(held.holding(61_000));
		held.observe("invite", 61_000);
		assertFalse(held.holding(61_000), "Seeing the same invitation again does not start over");
		held.observe("next", 62_000);
		assertTrue(held.holding(62_000));
		held.clear();
		assertFalse(held.holding(62_000));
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

	@Test void remoteLeaderSurvivesRosterCanonicalizationAfterAnUnobservedPromotion() {
		Set<String> nativeRoster = Set.of("memberone", "nickthree");
		Set<String> canonical = HoplitePartyRosterSync.canonicalRoster(nativeRoster, Set.of("memberone"), "MemberOne");
		assertEquals(nativeRoster, canonical);
		Set<String> accepted = HoplitePartyRosterSync.reconcileAcceptedAliases(canonical, "MemberOne", List.of("wSmoothie"),
			name -> name.equals("nickthree") ? "wSmoothie" : name);
		assertEquals(Set.of("memberone", "wsmoothie"), accepted);
		assertTrue(HoplitePartyRosterSync.staleFolderMember(accepted, "MemberOne", List.of("wSmoothie"), true).isEmpty());
	}

	@Test void pausedCloudPartyCanRecoverOnlyAfterNativeLeadershipChangedAndWasVerified() {
		assertTrue(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "access_paused", true, "wSmoothie", "MemberOne"));
		assertFalse(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "active", true, "wSmoothie", "MemberOne"));
		assertFalse(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "access_paused", false, "wSmoothie", "MemberOne"));
		assertFalse(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "access_paused", true, "", "MemberOne"));
		assertFalse(HoplitePartyRosterSync.canRecoverPausedParty(false, true, "access_paused", true, "MEMBERONE", "MemberOne"));
		assertFalse(HoplitePartyRosterSync.canRecoverPausedParty(true, true, "access_paused", true, "wSmoothie", "MemberOne"));
	}

	// A member who belongs to a different Party Folder can never be invited into
	// this one, so retrying is pure load: the backend logged 596 such conflicts in
	// half an hour. They must be skipped, and crucially skipped rather than
	// treated as the end of the search, or one blocked member starves everybody
	// behind them on the roster.
	@Test
	void blockedMembersAreSkippedWithoutStarvingTheRestOfTheRoster() {
		var roster = new java.util.LinkedHashSet<>(java.util.List.of("blocked", "waiting"));
		var invited = new java.util.HashMap<String, Long>();

		var withoutBlocks = HoplitePartyRosterSync.missingFolderMember(
			roster, "host", java.util.List.of(), invited, 100_000L, 60_000L, java.util.Set.of());
		assertEquals("blocked", withoutBlocks.orElse(""), "the first candidate is normally taken in order");

		var withBlock = HoplitePartyRosterSync.missingFolderMember(
			roster, "host", java.util.List.of(), invited, 100_000L, 60_000L, java.util.Set.of("blocked"));
		assertEquals("waiting", withBlock.orElse(""), "a blocked member must not stop the search");

		var allBlocked = HoplitePartyRosterSync.missingFolderMember(
			roster, "host", java.util.List.of(), invited, 100_000L, 60_000L,
			java.util.Set.of("blocked", "waiting"));
		assertTrue(allBlocked.isEmpty(), "nothing to invite when every candidate is blocked");
	}

	// The blocked set is keyed lower-case, matching how the integration stores it.
	@Test
	void blockedMatchingIgnoresRosterCasing() {
		var roster = new java.util.LinkedHashSet<>(java.util.List.of("MixedCase"));
		var found = HoplitePartyRosterSync.missingFolderMember(
			roster, "host", java.util.List.of(), new java.util.HashMap<>(), 100_000L, 60_000L,
			java.util.Set.of("mixedcase"));
		assertTrue(found.isEmpty(), "a blocked name must match regardless of roster casing");
	}
}
