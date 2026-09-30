package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Essential is resolved through the classloader, and on an installation without
 * it that lookup fails. It used to run on every client tick, so the loader
 * searched every installed mod jar twenty times a second before deciding the
 * class was still absent. A profile of a 183-mod instance attributed 2.86% of
 * client CPU to this mod, effectively all of it this failed lookup.
 *
 * Mods cannot appear or disappear mid-session, so the answer is fixed for the
 * life of the process and one lookup is enough.
 */
class EssentialLookupCachingTest {
	@BeforeEach @AfterEach void forget() {
		EssentialSharingContextResolver.forgetEssentialForTesting();
	}

	@Test void theLoaderIsAskedOnceNoMatterHowOftenTheContextIsResolved() {
		assertEquals(0, EssentialSharingContextResolver.lookupsForTesting());

		// Stand in for a few seconds of ticking.
		for (int i = 0; i < 200; i++) {
			EssentialSharingContextResolver.essentialForTesting();
		}

		assertEquals(1, EssentialSharingContextResolver.lookupsForTesting(),
			"a failed lookup must not be repeated; every repeat searches every mod jar");
	}

	@Test void absenceIsRememberedRatherThanRediscovered() {
		// Essential is not on the test classpath, so this is the absent path.
		assertNull(EssentialSharingContextResolver.essentialForTesting());
		assertNull(EssentialSharingContextResolver.essentialForTesting());
		assertEquals(1, EssentialSharingContextResolver.lookupsForTesting());
	}

	@Test void forgettingAllowsAFreshLookup() {
		EssentialSharingContextResolver.essentialForTesting();
		assertEquals(1, EssentialSharingContextResolver.lookupsForTesting());
		EssentialSharingContextResolver.forgetEssentialForTesting();
		EssentialSharingContextResolver.essentialForTesting();
		assertEquals(1, EssentialSharingContextResolver.lookupsForTesting());
	}
}
