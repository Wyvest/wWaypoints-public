package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HopliteChatListParserTest {
	@Test
	void friendScanStopsOnceEveryOnlineFriendWasFound() {
		var parser = new HopliteChatListParser(HopliteChatListParser.Kind.FRIENDS);
		assertTrue(parser.accept("Friend List (2/15 Online)"));
		assertTrue(parser.accept("wSmoothie (Online)"));
		assertTrue(parser.accept("MemberOne (Online)"));
		assertTrue(parser.accept("OfflineFriend (Offline)"));
		assertTrue(parser.accept("Page (1/2) | Next >"));

		assertTrue(parser.complete());
		assertEquals(java.util.Set.of("wsmoothie", "memberone"), parser.onlineFriends());
	}

	@Test
	void friendScanTreatsActivityAsOnlineAndFindsDecoratedFooter() {
		var parser = new HopliteChatListParser(HopliteChatListParser.Kind.FRIENDS);
		assertTrue(parser.accept("Friend List (3/135 Online)"));
		assertTrue(parser.accept("memberfour (In a Duels Lobby)"));
		assertTrue(parser.accept("MemberOne (In a Battle Royale Lobby)"));
		assertTrue(parser.accept("MemberThree (Playing Battle Royale - Civilization)"));
		assertTrue(parser.accept("OfflineFriend (Offline)"));
		assertTrue(parser.accept("Page (1/9) | Next >"));
		assertTrue(parser.complete());
		assertEquals(java.util.Set.of("memberfour", "memberone", "memberthree"), parser.onlineFriends());
	}

	@Test
	void friendScanRequestsAnotherPageWhenOnlineResultsRemain() {
		var parser = new HopliteChatListParser(HopliteChatListParser.Kind.FRIENDS);
		parser.accept("Friend List (2/15 Online)");
		parser.accept("wSmoothie (Online)");
		parser.accept("Page (1/2) | Next >");
		assertFalse(parser.complete());

		parser.nextPage();
		assertEquals(2, parser.requestedPage());
		parser.accept("Friend List (2/15 Online)");
		parser.accept("MemberOne (Online)");
		parser.accept("< Previous | Page (2/2)");
		assertTrue(parser.complete());
	}

	@Test
	void partyScanCollectsLeaderOnlineAndOfflineMembers() {
		var parser = new HopliteChatListParser(HopliteChatListParser.Kind.PARTY);
		assertFalse(parser.accept("unrelated chat"));
		parser.accept("Party Members (2/3 Online)");
		parser.accept("MemberOne (Leader) (Offline)");
		parser.accept("AnotherMember (Online)");
		parser.accept("wSmoothie (Offline)");
		parser.accept("Page (1/1)");

		assertTrue(parser.complete());
		assertEquals(3, parser.partyMembers().size());
		assertTrue(parser.partyMembers().stream()
			.anyMatch(member -> member.username().equals("MemberOne") && member.leader()
				&& Boolean.FALSE.equals(member.online())));
		assertTrue(parser.partyMembers().stream()
			.anyMatch(member -> member.username().equals("wSmoothie") && !member.leader()
				&& Boolean.FALSE.equals(member.online())));
	}

	@Test
	void partyScanKeepsBareOnlineMemberRows() {
		var parser = new HopliteChatListParser(HopliteChatListParser.Kind.PARTY);
		assertTrue(parser.accept("Party Members (2/2 Online)"));
		assertTrue(parser.accept("MemberOne"));
		assertTrue(parser.accept("wSmoothie (Leader) (Offline)"));
		assertTrue(parser.accept("Page (1/1)"));

		assertTrue(parser.complete());
		assertEquals(2, parser.partyMembers().size());
		assertTrue(parser.partyMembers().stream()
			.anyMatch(member -> member.username().equals("MemberOne") && !member.leader()));
		assertTrue(parser.partyMembers().stream()
			.anyMatch(member -> member.username().equals("wSmoothie") && member.leader()));
	}

	@Test
	void partyScanRejectsAnIncompleteFinalPage() {
		var parser = new HopliteChatListParser(HopliteChatListParser.Kind.PARTY);
		parser.accept("Party Members (2/3 Online)");
		parser.accept("MemberOne (Leader) (Online)");
		parser.accept("wSmoothie (Online)");
		parser.accept("Page (1/1)");

		assertFalse(parser.complete());
		assertFalse(parser.hasNextPage());
	}
}
