package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EarlyAccessPerkTest {
	@Test void everyEarlyAccessPerkCarriesTheSameTierClarification() {
		assertEquals(EarlyAccessPerk.TITLE, GeneralMembershipBenefits.BENEFITS.get(3).title());
		assertEquals(EarlyAccessPerk.TITLE, SendMembershipBenefits.BENEFITS.get(3).title());
		assertTrue(PartyMembershipBenefits.PERKS.contains(EarlyAccessPerk.PARTY_TITLE));
		assertTrue(MembershipOfferLayout.EXTRA.endsWith("*"));
		assertTrue(EarlyAccessPerk.TOOLTIP.contains("not included in the $3/month"));
		assertTrue(EarlyAccessPerk.TOOLTIP.contains("Early Access + wWaypoint Sharing"));
		assertTrue(EarlyAccessPerk.TOOLTIP.contains("Early Access alone does not include waypoint sharing"));
	}

	@Test void markerTracksTheFinalWrappedLineAndOnlyItsOwnHoverArea() {
		var bounds = EarlyAccessPerk.markerBounds(100, 200, 84, 2, 11, 6, 9);
		assertTrue(bounds.contains(180, 223));
		assertFalse(bounds.contains(110, 223), "Hovering the perk body is not the asterisk");
		assertFalse(bounds.contains(180, 201), "Wrapped markers are not on the first line");
		assertFalse(bounds.contains(bounds.x() + bounds.width(), 223));
		assertFalse(bounds.contains(180, bounds.y() + bounds.height()));
	}

	@Test void logicalHoverWorksAtNonDefaultScaleNearBottomAndRightEdges() {
		var bounds = EarlyAccessPerk.markerBounds(550, 390, 44, 0, 11, 6, 9);
		for (float scale : new float[]{0.75f, 1.5f, 2f}) {
			int screenMouseX = Math.round(590 * scale);
			int screenMouseY = Math.round(395 * scale);
			assertTrue(bounds.contains(Math.round(screenMouseX / scale), Math.round(screenMouseY / scale)));
			assertFalse(bounds.contains(Math.round((screenMouseX - 30 * scale) / scale), Math.round(screenMouseY / scale)));
		}
	}
}
