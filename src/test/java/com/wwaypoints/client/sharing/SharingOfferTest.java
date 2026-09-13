package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class SharingOfferTest {
	@Test void expiryUsesTorontoStartOfDayAndSeasonalOffset() {
		var summer = new SharingOfferService.Offer(true, true, LocalDate.parse("2026-10-31"), false, 1);
		assertTrue(summer.partyAvailableAt(Instant.parse("2026-10-31T03:59:59Z")));
		assertFalse(summer.partyAvailableAt(Instant.parse("2026-10-31T04:00:00Z")));
		var winter = new SharingOfferService.Offer(true, true, LocalDate.parse("2026-12-01"), false, 2);
		assertTrue(winter.partyAvailableAt(Instant.parse("2026-12-01T04:59:59Z")));
		assertFalse(winter.partyAvailableAt(Instant.parse("2026-12-01T05:00:00Z")));
	}
	@Test void trialDoesNotEnablePartyAndServerInactiveWins() {
		var offer = SharingOfferService.Offer.parse(JsonParser.parseString("""
			{"party_promotion_enabled":false,"party_promotion_active":false,"party_promotion_expires_on":"",
			 "patreon_trial_available":true,"revision":3}
			""").getAsJsonObject());
		assertTrue(offer.trialAvailable());
		assertFalse(offer.partyAvailableAt(Instant.now()));
		assertFalse(new SharingOfferService.Offer(true, false, null, true, 1).partyAvailableAt(Instant.now()));
		assertFalse(new SharingOfferService.Offer(true, true, null, false, 1).partyAvailableAt(Instant.now()));
	}
}
