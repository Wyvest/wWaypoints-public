package com.wwaypoints.client.sharing;

/** Coalesces edits without postponing an upload indefinitely during continuous input. */
final class SharingUploadSchedule {
	private static final long DEBOUNCE_MS = 350L;
	private boolean dirty;
	private long due;

	void changed(long now) {
		if (!dirty) due = now + DEBOUNCE_MS;
		dirty = true;
	}

	boolean ready(long now) { return dirty && now >= due; }
	boolean pending() { return dirty; }
	boolean canUpload(long now, boolean writing, boolean recoveryRequired) {
		return ready(now) && !writing && !recoveryRequired;
	}
	boolean deferRefresh(long now, long requestedAt, boolean recoveryRequired) {
		// A continuous editor gets priority, but membership refreshes still get a turn.
		return dirty && !recoveryRequired && !refreshOverdue(now, requestedAt);
	}
	boolean refreshOverdue(long now, long requestedAt) { return now - requestedAt >= 2_000L; }
	long queuedMs(long now) { return dirty ? Math.max(0L, now - (due - DEBOUNCE_MS)) : 0L; }
	void consumed() { dirty = false; }

	/** Throttling rejects the write before commit, so keep edits without requesting a conflict read. */
	boolean failed(Throwable error, long now) {
		if (!SharingRetryBackoff.rejectedBeforeCommit(error)) return error != null;
		changed(now);
		due = Math.max(due, now + SharingRetryBackoff.retryAfterMillis(error));
		return false;
	}
}
