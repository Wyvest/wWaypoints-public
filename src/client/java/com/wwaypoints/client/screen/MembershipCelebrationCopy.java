package com.wwaypoints.client.screen;

/** Shared copy for live celebrations and their previews. Select once per playback. */
final class MembershipCelebrationCopy {
	static final String DETAIL = "Your membership is active.";
	private MembershipCelebrationCopy() { }
	static String chooseTitle() {
		return java.util.concurrent.ThreadLocalRandom.current().nextBoolean()
			? "You're a part of what's next." : "Thanks for making this possible.";
	}
}
