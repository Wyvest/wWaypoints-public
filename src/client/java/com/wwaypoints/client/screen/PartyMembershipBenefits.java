package com.wwaypoints.client.screen;

import java.util.List;

/** Creator-confirmed starting price; tier-specific extras are selected on Patreon. */
final class PartyMembershipBenefits {
	static final String PRICE = "$3";
	static final String PRICE_NOTE = "covers your whole party";
	static final List<String> PERKS = List.of("Live waypoints for every party member",
		"Share waypoints outside Hoplite", "Early access to mods and releases");
	static final String TIER_NOTE = "Perks vary by membership tier.";
	static final String BILLING = "Choose your tier on Patreon. Billed monthly.";
	static final int PRICE_HEIGHT = 44;
	static final int ICON_SIZE = 16;
	static final int ICON_SPACE = 24;

	private PartyMembershipBenefits() { }

	static String action() { return "Power my party for " + PRICE + " a month"; }
}
