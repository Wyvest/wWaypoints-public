package com.wwaypoints.client.screen;

import java.util.List;
import java.util.function.BiFunction;

/** General membership overview, with a measured two-column benefit grid. */
final class GeneralMembershipBenefits {
	static final String PRICE_NOTE = "/ month for live sharing";
	static final String TIER_NOTE = "Benefits vary by membership tier";
	static final String TIERS_LINK = "See all tiers on Patreon";
	static final int PRICE_HEIGHT = 40;
	static final int CARD_GAP = 10;
	static final int CARD_PADDING = 10;
	static final int ICON_SIZE = 16;
	static final List<SendMembershipBenefits.Benefit> BENEFITS = List.of(
		new SendMembershipBenefits.Benefit("One-time sends", "Send/receive waypoints to anyone in your world", "sharing_sent"),
		new SendMembershipBenefits.Benefit("Shared folders", "A folder that stays in sync with teammates, even offline", "folder_open"),
		new SendMembershipBenefits.Benefit("Party folders", "Hoplite-managed folders that sync with your party", "folder_closed"),
		new SendMembershipBenefits.Benefit(EarlyAccessPerk.TITLE, "Get new mods and releases first", "nav_integrations"));

	private GeneralMembershipBenefits() { }

	static int cardWidth() {
		return (MembershipOfferLayout.WIDTH - MembershipOfferLayout.PADDING * 2 - CARD_GAP) / 2;
	}

	static int rowHeight(int row, int lineHeight, BiFunction<String, Integer, Integer> lines) {
		int width = cardWidth() - CARD_PADDING * 2;
		int maxLines = 0;
		for (int i = row * 2; i < row * 2 + 2; i++) {
			var benefit = BENEFITS.get(i);
			maxLines = Math.max(maxLines, lines.apply(benefit.title(), width) + lines.apply(benefit.description(), width));
		}
		return CARD_PADDING * 2 + ICON_SIZE + 8 + maxLines * (lineHeight + 2) + 2;
	}

	static int gridHeight(int lineHeight, BiFunction<String, Integer, Integer> lines) {
		return rowHeight(0, lineHeight, lines) + CARD_GAP + rowHeight(1, lineHeight, lines);
	}
}
