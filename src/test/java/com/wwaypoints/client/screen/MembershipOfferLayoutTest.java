package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import java.util.function.BiFunction;
import static org.junit.jupiter.api.Assertions.*;

class MembershipOfferLayoutTest {
	private static final BiFunction<String, Integer, Integer> NORMAL_FONT = (text, width) ->
		Math.max(1, (text.length() * 6 + width - 1) / width);

	@Test void everyOfferStaysPopupSizedWithConsistentPaddingAndSeparatedActions() {
		for (var offer : MembershipOffer.values()) {
			var layout = MembershipOfferLayout.measure(offer, 9, NORMAL_FONT);
			assertEquals(400, MembershipOfferLayout.WIDTH);
			assertTrue(layout.height() <= 540, "Keep default-font offers compact: " + offer);
			assertEquals(MembershipOfferLayout.PADDING, layout.title() - 24);
			assertEquals(MembershipOfferLayout.PADDING, layout.height() - layout.footer() - MembershipOfferLayout.FOOTER_HEIGHT);
			assertTrue(layout.title() + 22 + MembershipOfferLayout.GAP <= layout.rule());
			assertTrue(layout.rule() < layout.extra());
			assertTrue(layout.extra() < layout.status());
			assertEquals(offer.showsBenefitGrid() ? 19 : 4,
				layout.action() - layout.status());
			assertEquals(MembershipOfferLayout.ACTION_HEIGHT + 8, layout.billing() - layout.action());
			assertTrue(layout.billing() + 11 + MembershipOfferLayout.GAP <= layout.footer());
		}
	}

	@Test void tallerAndWiderFontMetricsExpandLayoutInsteadOfOverlappingActions() {
		for (var offer : MembershipOffer.values()) {
			var normal = MembershipOfferLayout.measure(offer, 9, NORMAL_FONT);
			var larger = MembershipOfferLayout.measure(offer, 12, (text, width) -> NORMAL_FONT.apply(text, width / 2));
			assertTrue(larger.action() > normal.action());
			assertTrue(larger.height() > normal.height());
		}
	}

	@Test void partyPriceAndVisualSitBelowTheFullWidthHeadingWithThreeMeasuredPerks() {
		int contentWidth = MembershipOfferLayout.WIDTH - MembershipOfferLayout.PADDING * 2;
		assertEquals(contentWidth, MembershipOfferLayout.titleWidth(MembershipOffer.ONE_TIME));
		assertEquals(contentWidth, MembershipOfferLayout.titleWidth(MembershipOffer.LIVE_FOLDER));
		assertEquals(contentWidth, MembershipOfferLayout.titleWidth(MembershipOffer.PARTY));
		var party = MembershipOfferLayout.measure(MembershipOffer.PARTY, 9, NORMAL_FONT);
		assertTrue(party.perks() - party.extra() - MembershipOfferLayout.GAP >= MembershipOfferLayout.PARTY_VISUAL_HEIGHT);
		int perksHeight = PartyMembershipBenefits.PERKS.stream()
			.mapToInt(text -> MembershipOfferLayout.perkHeight(text, 9, NORMAL_FONT)).sum();
		assertEquals(perksHeight + 4, party.tierNote() - party.perks());
		assertTrue(party.tierNote() + 11 <= party.status());
		assertTrue(party.height() <= 430);
		assertTrue(MembershipOfferLayout.measure(MembershipOffer.LIVE_FOLDER, 9, NORMAL_FONT).perks() > 0);
	}

	@Test void sendingPriceFourBenefitRowsAndTierLinkStaySeparated() {
		var send = MembershipOfferLayout.measure(MembershipOffer.ONE_TIME, 9, NORMAL_FONT);
		assertTrue(send.perks() - send.extra() - MembershipOfferLayout.GAP >= SendMembershipBenefits.PRICE_HEIGHT);
		int rowHeight = SendMembershipBenefits.BENEFITS.stream()
			.mapToInt(benefit -> SendMembershipBenefits.rowHeight(benefit, 9, NORMAL_FONT)).sum();
		assertEquals(rowHeight + 4, send.tierNote() - send.perks());
		assertTrue(send.status() >= send.tierNote() + 11);
		assertTrue(send.footer() >= send.billing() + 20 + MembershipOfferLayout.GAP);
		var feedback = MembershipOfferLayout.measure(MembershipOffer.ONE_TIME, 9, NORMAL_FONT, 3);
		assertEquals(41, feedback.action() - send.action());
		assertEquals(41, feedback.height() - send.height());
	}

	@Test void eachOfferFitsSmallWindowAndPreservesIntegerPixelsWhenPossible() {
		for (var offer : MembershipOffer.values()) {
			var layout = MembershipOfferLayout.measure(offer, 9, NORMAL_FONT);
			for (int[] viewport : new int[][] {{427, 240}, {480, 540}, {960, 540}}) {
				float scale = ModalScaleFit.fit(1.5f, 2, viewport[0], viewport[1], MembershipOfferLayout.WIDTH + 24, layout.height() + 24);
				assertTrue((MembershipOfferLayout.WIDTH + 24) * scale <= viewport[0] + 0.001);
				assertTrue((layout.height() + 24) * scale <= viewport[1] + 0.001);
				if (viewport[1] * 2 >= layout.height() + 24) assertEquals(Math.rint(scale * 2), scale * 2);
			}
		}
	}

	@Test void generalGridKeepsTierNoteImmediatelyAboveActionIncludingAccountFeedback() {
		var general = MembershipOfferLayout.measure(MembershipOffer.GENERAL, 9, NORMAL_FONT);
		int contentWidth = MembershipOfferLayout.WIDTH - MembershipOfferLayout.PADDING * 2;
		assertEquals(contentWidth, GeneralMembershipBenefits.cardWidth() * 2 + GeneralMembershipBenefits.CARD_GAP);
		assertEquals(4, GeneralMembershipBenefits.BENEFITS.size());
		assertEquals(GeneralMembershipBenefits.gridHeight(9, NORMAL_FONT) + MembershipOfferLayout.GAP,
			general.status() - general.perks());
		assertEquals(general.status(), general.tierNote());
		assertEquals(19, general.action() - general.tierNote());
		var feedback = MembershipOfferLayout.measure(MembershipOffer.GENERAL, 9, NORMAL_FONT, 3);
		assertEquals(general.status(), feedback.status());
		assertEquals(45, feedback.tierNote() - general.tierNote());
		assertEquals(19, feedback.action() - feedback.tierNote());
		assertEquals(45, feedback.height() - general.height());
		assertTrue(general.footer() >= general.billing() + 20 + MembershipOfferLayout.GAP);
	}

	@Test void partyCollapsesEmptyFeedbackButReservesMeasuredAccountMessages() {
		var compact = MembershipOfferLayout.measure(MembershipOffer.PARTY, 9, NORMAL_FONT);
		var feedback = MembershipOfferLayout.measure(MembershipOffer.PARTY, 9, NORMAL_FONT, 3);
		assertEquals(41, feedback.height() - compact.height());
		assertEquals(41, feedback.action() - compact.action());
		assertTrue(compact.height() < 390);
		assertEquals(feedback, MembershipOfferLayout.measure(MembershipOffer.PARTY, 9, NORMAL_FONT, 99));
	}

	@Test void sharedFolderOfferIncludesFullGridAndMeasuredFeedback() {
		assertTrue(MembershipOffer.LIVE_FOLDER.rule.contains("Share waypoints in real time"));
		assertTrue(MembershipOffer.LIVE_FOLDER.action().contains("$3/mo"));
		var layout = MembershipOfferLayout.measure(MembershipOffer.LIVE_FOLDER, 9, NORMAL_FONT, 3);
		assertEquals(GeneralMembershipBenefits.gridHeight(9, NORMAL_FONT) + MembershipOfferLayout.GAP,
			layout.status() - layout.perks());
		assertEquals(45, layout.tierNote() - layout.status());
		assertTrue(layout.action() > layout.tierNote());
	}

	@Test void developerPreviewFitsBelowPaidActionAndDoesNotAffectOtherOffers() {
		var normal = MembershipOfferLayout.measure(MembershipOffer.PARTY, 9, NORMAL_FONT, 0);
		var preview = MembershipOfferLayout.measure(MembershipOffer.PARTY, 9, NORMAL_FONT, 0, 34);
		assertEquals(normal.action() + MembershipOfferLayout.ACTION_HEIGHT + 8, preview.freePreview());
		assertEquals(preview.freePreview() + 34 + 8, preview.billing());
		assertEquals(normal.height() + 42, preview.height());
		assertEquals(-1, normal.freePreview());
		assertEquals(MembershipOfferLayout.measure(MembershipOffer.ONE_TIME, 9, NORMAL_FONT, 3),
			MembershipOfferLayout.measure(MembershipOffer.ONE_TIME, 9, NORMAL_FONT, 3, 34));
	}
}
