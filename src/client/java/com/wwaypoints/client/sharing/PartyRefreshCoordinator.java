package com.wwaypoints.client.sharing;

/** Orders authoritative read application behind writes without serializing their network trips. */
final class PartyRefreshCoordinator {
	private long generation;
	private Runnable deferred;

	long begin() { return ++generation; }
	boolean accepts(long request) { return request == generation; }

	void complete(long request, boolean writing, Runnable reconciliation) {
		if (!accepts(request)) return;
		if (writing) deferred = reconciliation;
		else reconciliation.run();
	}

	void afterSuccessfulUpload() {
		Runnable reconciliation = deferred;
		deferred = null;
		if (reconciliation != null) reconciliation.run();
	}

	void invalidate() {
		generation++;
		deferred = null;
	}
}
