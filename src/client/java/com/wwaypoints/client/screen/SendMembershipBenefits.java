package com.wwaypoints.client.screen;

import java.util.List;
import java.util.function.BiFunction;

/** Send-offer copy and measured two-line benefit rows, separate from party sponsorship. */
final class SendMembershipBenefits {
	static final String PRICE_NOTE = "/ month for sharing membership";
	static final String TIER_NOTE = "Benefits vary by membership tier";
	static final String TIERS_LINK = "See all tiers on Patreon";
	static final int PRICE_HEIGHT = 40;
	static final int ICON_SPACE = 24;
	static final List<Benefit> BENEFITS = List.of(
		new Benefit("Waypoint and preset sharing", "Unlimited sends when you or the recipient has membership; free during the sharing trial", "sharing_sent"),
		new Benefit("Shared folders", "Own 10 synced folders with membership; free accounts own 1", "folder_open"),
		new Benefit("Party folders", "Hoplite-managed folders that sync automatically with your party", "folder_closed"),
		new Benefit(EarlyAccessPerk.TITLE, "Get new mods and releases first", "nav_integrations"));

	private SendMembershipBenefits() { }

	record Benefit(String title, String description, String icon) { }

	static int rowHeight(Benefit benefit, int lineHeight, BiFunction<String, Integer, Integer> lines) {
		int width = MembershipOfferLayout.WIDTH - MembershipOfferLayout.PADDING * 2 - ICON_SPACE;
		return Math.max(16, (lines.apply(benefit.title(), width) + lines.apply(benefit.description(), width))
			* (lineHeight + 2) + 2) + 10;
	}
}
