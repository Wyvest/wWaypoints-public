package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SharingCreditPlanTest {
	@Test void disabledCreditsHideWalletAndDoNotAuthorizeFreeToFreeSends() {
		var charged = new SharingCreditService.Plan(List.of(quote(2, 10, true)), false, false);
		assertFalse(charged.requiresConfirmation());
		assertTrue(charged.needsMembership());
		assertFalse(new SharingCreditService.Plan(List.of(quote(0, 10, false)), false, false).needsMembership());
		assertFalse(new SharingCreditService.Plan(List.of(quote(2, 10, true)), false, true).needsMembership());
		var retry = quote(2, 10, true);
		retry.attempted = true;
		assertFalse(new SharingCreditService.Plan(List.of(retry), false, false).needsMembership());
		assertFalse(charged.blockedReason().isBlank());
		assertFalse(charged.blockedReason().toLowerCase().contains("credit"));
		assertFalse(charged.confirmation().toLowerCase().contains("credit"));
		assertEquals("", charged.expiry());
		assertEquals("", new SharingCreditService.Plan(List.of(quote(0, 10, false)), false, false).blockedReason());
		assertEquals("", SharingSendFeedback.receipt(new SharingApiClient.SendReceipt("id", 10, 0, false), false));
	}

	@Test void unavailablePolicyHidesWalletUntilServerExplicitlyEnablesIt() {
		JsonObject policy = new JsonObject();
		assertFalse(SharingCreditPolicy.enabled(policy));
		policy.addProperty("credits_enabled", false);
		assertFalse(SharingCreditPolicy.enabled(policy));
		policy.addProperty("credits_enabled", true);
		assertTrue(SharingCreditPolicy.enabled(policy));
	}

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
		assertTrue(plan.needsMembership());
		assertEquals("Not enough credits for all selected recipients.", plan.blockedReason());
	}

	@Test void insufficientCreditsOfferMembershipWithoutBlockingFreeOrAffordableSends() {
		assertTrue(new SharingCreditService.Plan(List.of(quote(1, 0, true))).needsMembership());
		assertFalse(new SharingCreditService.Plan(List.of(quote(0, 0, true))).needsMembership());
		assertFalse(new SharingCreditService.Plan(List.of(quote(2, 2, true))).needsMembership());
		assertTrue(new SharingCreditService.Plan(List.of(quote(1, 0, false))).needsMembership());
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
		assertFalse(plan.needsMembership());
		assertFalse(plan.confirmation().contains("Balance:"));
		assertTrue(plan.confirmation().contains("will not charge again"));
	}

	@Test void mixedRetryAndNewRecipientsCannotSkipNewSpendEligibility() {
		var retry = quote(4, 0, false);
		retry.attempted = true;
		var plan = new SharingCreditService.Plan(List.of(retry, quote(7, 2, false)));
		assertEquals("Retry saved recipients first; send to new recipients separately.", plan.blockedReason());
		assertFalse(plan.needsMembership());
	}

	@Test void largeBalanceAndAuthoritativeExpiryRemainReadableWithoutLocalClockEnforcement() {
		var attempt = quote(1, 10, true);
		attempt.authorize(new SharingApiClient.CreditQuote(1, 4_000_000_000L, true, "2026-10-31T04:00:00Z"));
		var plan = new SharingCreditService.Plan(List.of(attempt));
		assertEquals(4_000_000_000L, plan.balance());
		assertTrue(plan.confirmation().contains("4000000000"));
		assertEquals("Spend credits through October 30, 2026.", plan.expiry());
		assertEquals("", plan.blockedReason());
	}

	@Test void zeroCostSendsSkipConsentButMixedPaidSendsRequireIt() {
		assertFalse(new SharingCreditService.Plan(List.of(quote(0, 10, false))).requiresConfirmation());
		assertTrue(new SharingCreditService.Plan(List.of(quote(0, 10, true), quote(2, 10, true))).requiresConfirmation());
		var retry = quote(0, 10, true);
		retry.attempted = true;
		assertFalse(new SharingCreditService.Plan(List.of(retry)).requiresConfirmation());
	}

	@Test void novemberCutoffShowsLastSpendableDayWithoutTimeOrTimezone() {
		var attempt = quote(1, 10, true);
		attempt.authorize(new SharingApiClient.CreditQuote(1, 10, true, "2026-11-01T04:00:00Z"));
		assertEquals("Spend credits through October 31, 2026.", new SharingCreditService.Plan(List.of(attempt)).expiry());
	}

	@Test void paidSenderSeesNoWalletNoticeOrCreditRetryConfirmation() {
		var attempt = quote(3, 10, true);
		attempt.attempted = true;
		var plan = new SharingCreditService.Plan(List.of(attempt), true);
		assertEquals(3, plan.cost(), "Saved retry authorization remains unchanged");
		assertFalse(plan.requiresConfirmation());
		assertEquals("", plan.expiry());
		assertFalse(plan.confirmation().toLowerCase().contains("credit"));
		var receipt = new SharingApiClient.SendReceipt("delivery", 10, 0);
		assertEquals("", SharingSendFeedback.receipt(receipt, true));
		assertTrue(SharingSendFeedback.receipt(receipt, false).contains("Balance: 10 credits"));
	}

	private static OneTimeSendAttempt quote(int cost, int balance, boolean accepting) {
		var attempt = new OneTimeSendAttempt("uuid", new SharingWorldContext("s", "w", "d", "i", List.of()), "Friend", new JsonObject());
		attempt.authorize(new SharingApiClient.CreditQuote(cost, balance, accepting));
		return attempt;
	}
}
