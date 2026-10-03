package com.wwaypoints.client;

import com.wwaypoints.client.screen.UiToast;
import com.wwaypoints.protocol.WaypointsPolicyPayload;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ServerPolicyFeedbackTest {
	@AfterEach void reset() { ServerFeaturePolicy.reset(); UiToast.clear(); }

	@Test void restrictionNoticeUsesModStyleAndDoesNotRepeatForDuplicateOrUnknownBits() {
		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(6));
		UiToast notice = UiToast.current(System.currentTimeMillis());
		assertNotNull(notice);
		assertEquals(UiToast.Level.WARN, notice.level());
		assertTrue(notice.text().contains("Non-vanilla sneak features"));
		assertTrue(notice.text().contains("Sign-popup suppression"));
		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(6));
		assertSame(notice, UiToast.current(System.currentTimeMillis()));
		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(6 | 0x38));
		assertSame(notice, UiToast.current(System.currentTimeMillis()));
		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(99, 0, true));
		assertSame(notice, UiToast.current(System.currentTimeMillis()));
		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(1));
		assertEquals("Disabled on this server:\nwWaypoints", UiToast.current(System.currentTimeMillis()).text());
		ServerFeaturePolicy.reset();
		assertNull(UiToast.current(System.currentTimeMillis()));
	}

	@Test void resetPreservesAnUnrelatedNotice() {
		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(2));
		UiToast.post("Unrelated notice", UiToast.Level.GOOD, System.currentTimeMillis());
		ServerFeaturePolicy.reset();
		assertEquals("Unrelated notice", UiToast.current(System.currentTimeMillis()).text());
	}
}
