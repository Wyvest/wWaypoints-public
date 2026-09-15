package com.wwaypoints.client.screen;

/** Context-specific copy; checkout and the tier-specific benefit list remain on Patreon. */
enum MembershipOffer {
	GENERAL("Everything Patreon unlocks",
		"More ways to share, stay in sync, and explore what's next.", "Back"),
	ONE_TIME("Send and receive waypoints with anyone",
		"You and some selected recipients don’t have a paid Patreon membership. Subscribe to Patreon to send waypoints to anyone.",
		"Back to send"),
	ONE_TIME_EXHAUSTED("You've used all your credits",
		"Subscribe to Patreon for unlimited sharing. Keep sending waypoints to anyone without spending credits.", "Back to send"),
	LIVE_FOLDER("Unlock shared folders",
		"Subscribe to Patreon for " + PartyMembershipBenefits.PRICE + "/month to create shared folders. Only the folder owner subscribes; friends join free.", "Back"),
	PARTY("Give your whole party live waypoints",
		"One paid member powers live waypoints for the whole Hoplite party. Everyone else joins free.",
		"Back to party");

	final String title;
	final String rule;
	final String returnLabel;

	MembershipOffer(String title, String rule, String returnLabel) {
		this.title = title;
		this.rule = rule;
		this.returnLabel = returnLabel;
	}

	static String connectionLabel(boolean paid, boolean connected) {
		return paid || connected ? "Refresh access" : "Already a member? Connect";
	}

	enum Action { MEMBERSHIP, VERIFY, CONTINUE }

	static Action action(boolean paid, boolean partyPowered, boolean signedIn) {
		if (!paid && !partyPowered) return Action.MEMBERSHIP;
		return signedIn ? Action.CONTINUE : Action.VERIFY;
	}

	boolean showsBenefitGrid() { return this == GENERAL || this == LIVE_FOLDER; }
	boolean oneTime() { return this == ONE_TIME || this == ONE_TIME_EXHAUSTED; }

	int accent() {
		return switch (this) {
			case GENERAL -> 0xFF91DEC4;
			case ONE_TIME, ONE_TIME_EXHAUSTED -> 0xFF6CA5FF;
			case LIVE_FOLDER -> 0xFF91DEC4;
			case PARTY -> 0xFFEDC878;
		};
	}

	String action() {
		return switch (this) {
			case GENERAL -> "Unlock live sharing (" + PartyMembershipBenefits.PRICE + "/mo)";
			case ONE_TIME, ONE_TIME_EXHAUSTED -> "Unlock sharing (" + PartyMembershipBenefits.PRICE + "/mo)";
			case LIVE_FOLDER -> "Subscribe on Patreon (" + PartyMembershipBenefits.PRICE + "/mo)";
			case PARTY -> PartyMembershipBenefits.action();
		};
	}

	String action(boolean trialAvailable) { return trialAvailable ? "Try free trial" : action(); }

	static boolean trialAvailable() {
		Boolean preview = com.wwaypoints.client.dev.DeveloperPreviewState.trialPreview();
		return preview != null ? preview : com.wwaypoints.client.sharing.SharingOfferService.get().snapshot().trialAvailable();
	}
}
