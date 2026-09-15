package com.wwaypoints.client.sharing;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingCreditPolicyTest {
	private static final Instant NOW = Instant.parse("2026-09-15T12:00:00Z");
	@org.junit.jupiter.api.AfterEach void reset() { SharingCreditPolicy.accept("", new com.google.gson.JsonObject()); }

	private static com.google.gson.JsonObject response(String json) {
		return com.google.gson.JsonParser.parseString(json).getAsJsonObject();
	}

	@Test void sessionRefreshKeepsCreditDeadlineAndReceiptsUpdateTheDisplayedBalance() {
		SharingCreditPolicy.accept("a", response("{\"credits_enabled\":true,\"balance\":1,\"accepting\":true,\"expires_at\":\"2026-09-16T00:00:00Z\"}"));
		assertFalse(SharingCreditPolicy.exhaustedForSession("a", NOW));
		SharingCreditPolicy.accept("a", response("{\"credits_enabled\":true,\"balance\":0}"));
		SharingCreditPolicy.accept("a", response("{\"credits_enabled\":true,\"expires_at\":\"2026-09-15T00:00:00Z\"}"));
		assertTrue(SharingCreditPolicy.exhaustedForSession("a", NOW));
		assertFalse(SharingCreditPolicy.exhaustedForSession("b", NOW));
		assertFalse(SharingCreditPolicy.exhaustedForSession("a", Instant.parse("2026-09-16T00:00:00Z")));
		SharingCreditPolicy.accept("b", response("{\"credits_enabled\":true}"));
		assertFalse(SharingCreditPolicy.exhaustedForSession("b", NOW));
	}

	@Test void disabledOrExpiredServerPolicyRestoresDefaultCopy() {
		SharingCreditPolicy.accept("a", response("{\"credits_enabled\":true,\"balance\":0,\"accepting\":true}"));
		SharingCreditPolicy.rejected("other", "credit_expired");
		assertTrue(SharingCreditPolicy.exhaustedForSession("a", NOW));
		SharingCreditPolicy.rejected("a", "credit_expired");
		assertFalse(SharingCreditPolicy.exhaustedForSession("a", NOW));
		SharingCreditPolicy.accept("a", response("{\"credits_enabled\":true,\"balance\":0,\"accepting\":true}"));
		SharingCreditPolicy.accept("a", response("{\"credits_enabled\":false}"));
		assertFalse(SharingCreditPolicy.exhaustedForSession("a", NOW));
		SharingCreditPolicy.accept("a", response("{\"credits_enabled\":true}"));
		assertFalse(SharingCreditPolicy.exhaustedForSession("a", NOW));
	}

	@Test void exhaustionCopyRequiresConfirmedZeroBalanceAndActiveWindow() {
		assertTrue(SharingCreditPolicy.exhausted(true, true, 0L, NOW.plusSeconds(1), NOW));
		assertFalse(SharingCreditPolicy.exhausted(false, true, 0L, NOW.plusSeconds(1), NOW));
		assertFalse(SharingCreditPolicy.exhausted(true, false, 0L, NOW.plusSeconds(1), NOW));
		assertFalse(SharingCreditPolicy.exhausted(true, true, null, NOW.plusSeconds(1), NOW));
		assertFalse(SharingCreditPolicy.exhausted(true, true, 1L, NOW.plusSeconds(1), NOW));
		assertFalse(SharingCreditPolicy.exhausted(true, true, 0L, NOW, NOW));
		assertFalse(SharingCreditPolicy.exhausted(true, true, 0L, NOW.minusSeconds(1), NOW));
	}

	@Test void serverAcceptingSupportsWindowsWithoutAnExpiry() {
		assertTrue(SharingCreditPolicy.exhausted(true, true, 0L, null, NOW));
		assertFalse(SharingCreditPolicy.exhausted(true, false, 0L, null, NOW));
	}
}
