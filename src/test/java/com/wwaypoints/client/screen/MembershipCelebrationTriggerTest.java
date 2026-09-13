package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MembershipCelebrationTriggerTest {
	@Test void paidActivationWaitsForContinueAndPlaysOnce() {
		var trigger = new MembershipCelebrationTrigger(false);
		assertFalse(trigger.continueWith(false, false));
		assertFalse(trigger.continueWith(true, false));
		assertFalse(trigger.continueWith(false, true));
		assertTrue(trigger.continueWith(true, true));
		assertFalse(trigger.continueWith(true, true));
	}
	@Test void existingMembersDoNotCelebrateByOpeningAnOfferButRelinkingDoes() {
		var trigger = new MembershipCelebrationTrigger(true);
		assertFalse(trigger.continueWith(true, true));
		trigger.linking();
		assertTrue(trigger.continueWith(true, true));
	}
	@Test void sponsoredFreePartyDoesNotCelebratePersonalMembership() {
		var trigger = new MembershipCelebrationTrigger(false);
		assertFalse(trigger.continueWith(true, false));
	}
}
