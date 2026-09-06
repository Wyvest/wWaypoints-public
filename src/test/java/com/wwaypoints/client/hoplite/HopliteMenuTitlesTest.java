package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HopliteMenuTitlesTest {
	@Test
	void recognizesBothObservedPartyMenuVariants() {
		assertTrue(HopliteMenuTitles.party("\ue234\ue2fa\ue234"));
		assertTrue(HopliteMenuTitles.party("\ue234\ue293\ue234"));
	}

	@Test
	void keepsFriendsAndUnrelatedMenusSeparate() {
		assertTrue(HopliteMenuTitles.friends("\ue28c"));
		assertFalse(HopliteMenuTitles.party("\ue28c"));
		assertFalse(HopliteMenuTitles.party("Chest"));
		assertFalse(HopliteMenuTitles.friends("\ue2fa"));
	}
}
