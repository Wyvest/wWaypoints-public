package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The browser wait polls /api/v1/auth/session every two seconds because the
 * browser cannot tell the game when a Patreon flow finishes. It used to do so
 * without any bound, so a player who opened the page and closed the tab polled
 * forever: 1,800 requests an hour from one client, thirty times the rate of the
 * presence heartbeat that was removed for being wasteful, and nothing ended it
 * but a restart.
 */
class PatreonLinkWaitBoundTest {
	@Test void theWaitIsBoundedAndTheBoundIsSane() {
		long waitMs = SharingAuthService.linkWaitMillis();
		assertTrue(waitMs > 0, "the wait must be bounded");
		// Long enough that nobody completing the flow is cut off.
		assertTrue(waitMs >= TimeUnit.MINUTES.toMillis(2),
			"too short to complete a browser sign-in: " + waitMs);
		// Short enough that abandoning it costs requests in the hundreds, not
		// thousands. At one poll every two seconds this is the whole cost.
		long polls = waitMs / TimeUnit.SECONDS.toMillis(2);
		assertTrue(polls <= 200, "an abandoned flow would cost " + polls + " requests");
	}
}
