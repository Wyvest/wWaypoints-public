package com.wwaypoints.client.sharing;

/** Presence signals carry discovery changes; scoped Party signals carry cloud state. */
final class PartyPresenceRefresh {
	private PartyPresenceRefresh() { }

	static void request(boolean cloudConfirmed, boolean localOnly, boolean nativeActive, boolean acceptancePending,
		Runnable fullRefresh, Runnable rosterRefresh, Runnable cleanupRefresh) {
		request(cloudConfirmed, localOnly, nativeActive, acceptancePending, false, fullRefresh, rosterRefresh, cleanupRefresh);
	}

	static void request(boolean cloudConfirmed, boolean localOnly, boolean nativeActive, boolean acceptancePending,
		boolean worldOnly, Runnable fullRefresh, Runnable rosterRefresh, Runnable cleanupRefresh) {
		if (acceptancePending || !cloudConfirmed && (localOnly || nativeActive)) {
			// Full recovery also requests roster and pending native cleanup through requestSync.
			fullRefresh.run();
		} else {
			if (!worldOnly) rosterRefresh.run();
			// Even TAB-only hints retain the opportunity to resume exhausted departures.
			cleanupRefresh.run();
		}
	}
}
