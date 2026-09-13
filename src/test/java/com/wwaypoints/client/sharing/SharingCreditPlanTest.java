package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SharingCreditPlanTest {
	@Test void serverQuotesAggregateCostIncludingZeroCostPatreonExemptions() {
		var plan = new SharingCreditService.Plan(List.of(quote(2, 10, true), quote(0, 10, true), quote(2, 10, true)));
		assertEquals(4, plan.cost());
		assertEquals(10, plan.balance());
		assertEquals("", plan.blockedReason());
		assertTrue(plan.confirmation().contains("4 credits"));
	}

	@Test void insufficientCombinedBalanceDoesNotOfferAnAvoidablePartialSend() {
		var plan = new SharingCreditService.Plan(List.of(quote(7, 10, true), quote(7, 10, true)));
		assertEquals(14, plan.cost());
		assertEquals("Not enough credits for all selected recipients.", plan.blockedReason());
	}

	@Test void spendingDisabledStillAllowsZeroCostExemptions() {
		assertEquals("", new SharingCreditService.Plan(List.of(quote(0, 10, false))).blockedReason());
		assertFalse(new SharingCreditService.Plan(List.of(quote(1, 10, false))).blockedReason().isEmpty());
	}

	@Test void uncertainRetryUsesPriorAuthorizationRatherThanCachedWalletEligibility() {
		var attempt = quote(4, 0, false);
		attempt.attempted = true;
		var plan = new SharingCreditService.Plan(List.of(attempt));
		assertEquals("", plan.blockedReason());
		assertTrue(plan.retrying());
		assertFalse(plan.confirmation().contains("Balance:"));
		assertTrue(plan.confirmation().contains("will not charge again"));
	}

	@Test void mixedRetryAndNewRecipientsCannotSkipNewSpendEligibility() {
		var retry = quote(4, 0, false);
		retry.attempted = true;
		var plan = new SharingCreditService.Plan(List.of(retry, quote(7, 2, false)));
		assertEquals("Retry saved recipients first; send to new recipients separately.", plan.blockedReason());
	}

	@Test void largeBalanceAndAuthoritativeExpiryRemainReadableWithoutLocalClockEnforcement() {
		var attempt = quote(1, 10, true);
		attempt.authorize(new SharingApiClient.CreditQuote(1, 4_000_000_000L, true, "2026-10-31T04:00:00Z"));
		var plan = new SharingCreditService.Plan(List.of(attempt));
		assertEquals(4_000_000_000L, plan.balance());
		assertTrue(plan.confirmation().contains("4000000000"));
		assertTrue(plan.expiry().contains("2026-10-31 00:00 EDT"));
		assertEquals("", plan.blockedReason());
	}

	private static OneTimeSendAttempt quote(int cost, int balance, boolean accepting) {
		var attempt = new OneTimeSendAttempt("uuid", new SharingWorldContext("s", "w", "d", "i", List.of()), "Friend", new JsonObject());
		attempt.authorize(new SharingApiClient.CreditQuote(cost, balance, accepting));
		return attempt;
	}
}
