package com.wwaypoints.client.screen;

/** One celebration per successful link/activation flow, consumed only by Continue. */
final class MembershipCelebrationTrigger {
	private boolean pending;
	MembershipCelebrationTrigger(boolean alreadyPaid) { pending = !alreadyPaid; }
	void linking() { pending = true; }
	boolean continueWith(boolean signedIn, boolean paid) {
		if (!pending || !signedIn || !paid) return false;
		pending = false;
		return true;
	}
}
