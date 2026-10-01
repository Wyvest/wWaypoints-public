package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Browser completion is event-driven, but an abandoned flow must still end. */
class PatreonLinkWaitBoundTest {
	@Test void theWaitIsBoundedAndTheBoundIsSane() throws Exception {
		var bound = SharingAuthService.class.getDeclaredField("BROWSER_WAIT_MS");
		bound.setAccessible(true);
		long waitMs = bound.getLong(null);
		assertTrue(waitMs > 0, "the wait must be bounded");
		// Long enough that nobody completing the flow is cut off.
		assertTrue(waitMs >= TimeUnit.MINUTES.toMillis(2),
			"too short to complete a browser sign-in: " + waitMs);
		assertTrue(waitMs <= TimeUnit.MINUTES.toMillis(5),
			"an abandoned flow must not leave the account panel waiting indefinitely");
	}
}
