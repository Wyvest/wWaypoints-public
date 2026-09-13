package com.wwaypoints.client.screen;

import java.util.function.BiFunction;

/** Compact, measured popup with one rhythm for text, actions and outer padding. */
record MembershipOfferLayout(int title, int rule, int extra, int perks, int tierNote, int status, int action, int freePreview, int freePreviewHeight, int billing,
	int footer, int height) {
	static final int WIDTH = 400;
	static final int PADDING = 18;
	static final int GAP = 12;
	static final int ACTION_HEIGHT = 30;
	static final int FOOTER_HEIGHT = 26;
	static final int BACK_WIDTH = 110;
	static final int STATUS_LINES = 3;
	static final int PARTY_VISUAL_WIDTH = 98;
	static final int PARTY_VISUAL_HEIGHT = 36;
	static final String BILLING = "Tiers, benefits & recurring billing on Patreon.";
	static final String EXTRA = "Plus early-access mods & releases.";

	static int titleWidth(MembershipOffer offer) {
		return WIDTH - PADDING * 2;
	}

	static int perkHeight(String text, int lineHeight, BiFunction<String, Integer, Integer> lines) {
		return Math.max(PartyMembershipBenefits.ICON_SIZE,
			lines.apply(text, WIDTH - PADDING * 2 - PartyMembershipBenefits.ICON_SPACE) * (lineHeight + 2)) + 4;
	}

	static MembershipOfferLayout measure(MembershipOffer offer, int lineHeight, BiFunction<String, Integer, Integer> lines) {
		return measure(offer, lineHeight, lines, offer == MembershipOffer.LIVE_FOLDER ? STATUS_LINES : 0);
	}

	static MembershipOfferLayout measure(MembershipOffer offer, int lineHeight, BiFunction<String, Integer, Integer> lines, int statusLines) {
		return measure(offer, lineHeight, lines, statusLines, 0);
	}

	static MembershipOfferLayout measure(MembershipOffer offer, int lineHeight, BiFunction<String, Integer, Integer> lines,
		int statusLines, int previewHeight) {
		int w = WIDTH - PADDING * 2;
		int step = lineHeight + 2;
		int title = 24 + PADDING;
		int titleHeight = lines.apply(offer.title, titleWidth(offer) / 2) * step * 2;
		int rule = title + titleHeight + GAP;
		int extra = rule + lines.apply(offer.rule, w) * step + GAP;
		int perks = -1, tierNote = -1;
		int status;
		if (offer == MembershipOffer.PARTY) {
			perks = extra + Math.max(PartyMembershipBenefits.PRICE_HEIGHT, step * 3 + 8) + GAP;
			tierNote = perks;
			for (String perk : PartyMembershipBenefits.PERKS) tierNote += perkHeight(perk, lineHeight, lines);
			tierNote += 4;
			status = tierNote + lines.apply(PartyMembershipBenefits.TIER_NOTE, w) * step + 8;
		} else if (offer == MembershipOffer.ONE_TIME) {
			perks = extra + Math.max(SendMembershipBenefits.PRICE_HEIGHT, step * 3 + 8) + GAP;
			tierNote = perks;
			for (var benefit : SendMembershipBenefits.BENEFITS) tierNote += SendMembershipBenefits.rowHeight(benefit, lineHeight, lines);
			tierNote += 4;
			status = tierNote + lines.apply(SendMembershipBenefits.TIER_NOTE, w) * step + 8;
		} else if (offer == MembershipOffer.GENERAL) {
			perks = extra + Math.max(GeneralMembershipBenefits.PRICE_HEIGHT, step * 3 + 8) + GAP;
			status = perks + GeneralMembershipBenefits.gridHeight(lineHeight, lines) + GAP;
		} else status = extra + lines.apply(EXTRA, w) * step + GAP;
		// Detailed offers allocate feedback space only for actual account/selection messages.
		int feedbackLines = offer != MembershipOffer.LIVE_FOLDER ? Math.max(0, Math.min(STATUS_LINES, statusLines)) : STATUS_LINES;
		int action = status + feedbackLines * step + (feedbackLines > 0 ? GAP : 4);
		if (offer == MembershipOffer.GENERAL) {
			tierNote = status + feedbackLines * step + (feedbackLines > 0 ? GAP : 0);
			action = tierNote + lines.apply(GeneralMembershipBenefits.TIER_NOTE, w) * step + 8;
		}
		int freePreviewHeight = offer == MembershipOffer.PARTY ? Math.max(0, previewHeight) : 0;
		int freePreview = freePreviewHeight > 0 ? action + ACTION_HEIGHT + 8 : -1;
		int billing = freePreviewHeight > 0 ? freePreview + freePreviewHeight + 8 : action + ACTION_HEIGHT + 8;
		int footer = billing + lines.apply(offer == MembershipOffer.PARTY ? PartyMembershipBenefits.BILLING : BILLING, w) * step + GAP;
		if (offer == MembershipOffer.ONE_TIME || offer == MembershipOffer.GENERAL) footer = billing + 20 + GAP + 10;
		return new MembershipOfferLayout(title, rule, extra, perks, tierNote, status, action, freePreview, freePreviewHeight, billing, footer,
			footer + FOOTER_HEIGHT + PADDING);
	}
}
