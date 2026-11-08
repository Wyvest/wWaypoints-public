package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MembershipOfferTest {
	@Test void exhaustedOfferKeepsTheSendingLayoutAndPersonalizesOnlyTheCopy() {
		assertEquals("You've used all your credits", MembershipOffer.ONE_TIME_EXHAUSTED.title);
		assertTrue(MembershipOffer.ONE_TIME_EXHAUSTED.rule.contains("send waypoints to friends"));
		assertTrue(MembershipOffer.ONE_TIME_EXHAUSTED.oneTime());
		assertEquals(MembershipOffer.ONE_TIME.accent(), MembershipOffer.ONE_TIME_EXHAUSTED.accent());
		assertEquals(MembershipOffer.ONE_TIME.action(), MembershipOffer.ONE_TIME_EXHAUSTED.action());
	}
	@Test void trialFlagChangesOnlySubscriptionActionLabel() {
		for (var offer : MembershipOffer.values()) {
			assertEquals("Try free trial", offer.action(true));
			assertEquals(offer.action(), offer.action(false));
		}
		assertEquals(MembershipOffer.Action.CONTINUE, MembershipOffer.action(true, false, true));
	}
	@Test void connectionIsNotConfusedWithPaidEntitlement() {
		assertEquals("Already a member? Connect", MembershipOffer.connectionLabel(false, false));
		assertEquals("Refresh access", MembershipOffer.connectionLabel(false, true));
		assertEquals("Refresh access", MembershipOffer.connectionLabel(true, true));
	}

	@Test void eachFlowExplainsItsActualRuleAndKeepsAnExit() {
		assertEquals("You and some selected recipients don’t have a paid Patreon membership. "
			+ "Subscribe to Patreon to send waypoints to anyone.", MembershipOffer.ONE_TIME.rule);
		assertTrue(MembershipOffer.LIVE_FOLDER.rule.contains("even while you're offline"));
        assertFalse(MembershipOffer.LIVE_FOLDER.rule.contains("Free accounts"));
		assertTrue(MembershipOffer.PARTY.rule.contains("One paid member"));
		for (MembershipOffer offer : MembershipOffer.values()) assertTrue(offer.returnLabel.startsWith("Back"));
	}

	@Test void compactOffersKeepOneShortBenefitAndExplicitPatreonAction() {
		assertEquals("Send and receive waypoints with anyone", MembershipOffer.ONE_TIME.title);
		assertEquals("Unlock shared folders", MembershipOffer.LIVE_FOLDER.title);
		assertEquals("Give your whole party live waypoints", MembershipOffer.PARTY.title);
		for (var offer : MembershipOffer.values()) {
			if (offer == MembershipOffer.LIVE_FOLDER) assertTrue(offer.action().contains("Patreon"));
			assertFalse(offer.title.contains("\n"));
			assertTrue(offer.rule.split("\\s+").length <= (offer == MembershipOffer.ONE_TIME ? 24 : 20));
		}
		assertNotEquals(MembershipOffer.ONE_TIME.accent(), MembershipOffer.PARTY.accent());
		assertNotEquals(MembershipOffer.ONE_TIME.accent(), MembershipOffer.LIVE_FOLDER.accent());
	}

	@Test void sendingOfferDescribesPerksWithoutPromotionalQuotaComparisons() {
		assertEquals("Unlock sharing ($3/mo)", MembershipOffer.ONE_TIME.action());
		assertEquals(4, SendMembershipBenefits.BENEFITS.size());
		assertTrue(SendMembershipBenefits.BENEFITS.get(0).description().contains("Send locations to friends"));
        for (var benefit : SendMembershipBenefits.BENEFITS) {
            assertFalse(benefit.description().contains("Unlimited"));
            assertFalse(benefit.description().contains("free accounts"));
            assertFalse(benefit.description().contains("1 free"));
        }
		assertEquals(SendMembershipBenefits.BENEFITS.get(0).description(), GeneralMembershipBenefits.BENEFITS.get(0).description());
		assertTrue(SendMembershipBenefits.BENEFITS.get(2).description().contains("owner is offline"));
		assertEquals("Benefits vary by membership tier", SendMembershipBenefits.TIER_NOTE);
		assertEquals("See all tiers on Patreon", SendMembershipBenefits.TIERS_LINK);
	}

	@Test void partyOfferUsesConfirmedPriceAndQualifiesTierSpecificBenefits() {
		assertEquals("$3", PartyMembershipBenefits.PRICE);
		assertEquals("Power my party for $3 a month", MembershipOffer.PARTY.action());
		assertEquals(3, PartyMembershipBenefits.PERKS.size());
		assertEquals("Share waypoints outside Hoplite", PartyMembershipBenefits.PERKS.get(1));
		assertEquals("Perks vary by membership tier.", PartyMembershipBenefits.TIER_NOTE);
		assertTrue(PartyMembershipBenefits.BILLING.contains("Patreon"));
	}

	@Test void knownPaidOrSponsoredAccessNeverPromptsAnotherPurchaseDuringVerification() {
		assertEquals(MembershipOffer.Action.MEMBERSHIP, MembershipOffer.action(false, false, true));
		assertEquals(MembershipOffer.Action.MEMBERSHIP, MembershipOffer.action(false, false, false));
		assertEquals(MembershipOffer.Action.VERIFY, MembershipOffer.action(true, false, false));
		assertEquals(MembershipOffer.Action.VERIFY, MembershipOffer.action(false, true, false));
		assertEquals(MembershipOffer.Action.CONTINUE, MembershipOffer.action(true, false, true));
		assertEquals(MembershipOffer.Action.CONTINUE, MembershipOffer.action(false, true, true));
	}
}
