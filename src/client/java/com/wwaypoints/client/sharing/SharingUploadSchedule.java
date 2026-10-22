package com.wwaypoints.client.sharing;

/** Coalesces edits without postponing an upload indefinitely during continuous input. */
final class SharingUploadSchedule {
	private static final long DEBOUNCE_MS = 350L;
	private boolean dirty;
	private int rejectedAttempts;
	private long due;

	/** How long an edit settles; the backend can lengthen it when it is busy. */
	private static long debounce() { return Math.max(DEBOUNCE_MS, SharingStreamPace.current().uploadMillis()); }

	void changed(long now) {
		if (!dirty) due = now + debounce();
		dirty = true;
		rejectedAttempts = 0;
	}

	boolean ready(long now) { return dirty && rejectedAttempts < 3 && now >= due; }
	boolean pending() { return dirty; }
	boolean canUpload(long now, boolean writing, boolean recoveryRequired) {
		return ready(now) && !writing && !recoveryRequired;
	}
	boolean deferRefresh(long now, long requestedAt, boolean recoveryRequired) {
		// A continuous editor gets priority, but membership refreshes still get a turn.
		return dirty && !recoveryRequired && !refreshOverdue(now, requestedAt);
	}
	boolean refreshOverdue(long now, long requestedAt) { return now - requestedAt >= 2_000L; }
	long queuedMs(long now) { return dirty ? Math.max(0L, now - (due - debounce())) : 0L; }
	void consumed() { dirty = false; }
	/** Capacity deferral is not a rejected dispatch or a new edit. */
	void queued(long now) { if (!dirty) due = now; dirty = true; }

	/** Throttling rejects the write before commit, so keep edits without requesting a conflict read. */
	boolean failed(Throwable error, long now) {
		if (!SharingRetryBackoff.rejectedBeforeCommit(error)) return error != null;
		dirty = true;
		rejectedAttempts++;
		due = Math.max(due, now + SharingRetryBackoff.retryAfterMillis(error));
		return false;
	}
}
