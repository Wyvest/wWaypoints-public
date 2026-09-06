package com.wwaypoints.client.sharing;

import java.util.ArrayDeque;
import java.util.List;

/** Read-only, launch-enabled telemetry; all observations occur on the game thread. */
public final class PartySyncDiagnostics {
	private final boolean enabled;
	private long observedAt, queuedAt, readWait, writeWait, refreshWait, tickGap;
	private long previousTick;
	private String blocker = "idle";
	private Snapshot latest = new Snapshot(0, 0, 0, 0, 0, 0, 0, 0, "idle", 0);
	private Snapshot lastCompleted = latest;
	private final ArrayDeque<Event> events = new ArrayDeque<>();
	private long eventSequence;

	PartySyncDiagnostics() { this(Boolean.getBoolean("wwaypoints.partyTiming")); }
	PartySyncDiagnostics(boolean enabled) { this.enabled = enabled; }

	void observe(long now, boolean dirty, boolean reading, boolean writing, boolean refreshDue) {
		if (!enabled) return;
		if (queuedAt != 0 && observedAt != 0) {
			long elapsed = Math.max(0, now - observedAt);
			switch (blocker) {
				case "refresh_in_flight" -> readWait += elapsed;
				case "upload_in_flight" -> writeWait += elapsed;
				case "refresh_due" -> refreshWait += elapsed;
			}
		}
		if (dirty && queuedAt == 0) queuedAt = now;
		if (!dirty) queuedAt = readWait = writeWait = refreshWait = tickGap = 0;
		observedAt = now;
		blocker = !dirty ? "idle" : writing ? "upload_in_flight" : reading ? "refresh_in_flight"
			: refreshDue ? "refresh_due" : "batch_or_game_tick";
	}

	void tick(long now) {
		if (!enabled) return;
		if (queuedAt != 0 && previousTick != 0) tickGap = Math.max(tickGap, now - previousTick);
		previousTick = now;
	}

	void uploading(long queueMs) {
		if (!enabled) return;
		latest = new Snapshot(latest.uploads() + 1, queueMs, readWait, writeWait, refreshWait,
			tickGap, 0, 0, blocker, 0);
		queuedAt = readWait = writeWait = refreshWait = tickGap = 0;
		blocker = "idle";
	}

	void completed(long requestMs, long callbackQueueMs, long revision) {
		if (!enabled) return;
		latest = new Snapshot(latest.uploads(), latest.queuedMs(), latest.refreshBlockedMs(),
			latest.uploadBlockedMs(), latest.refreshDueMs(), latest.maxTickGapMs(), requestMs,
			callbackQueueMs, latest.lastBlocker(), revision);
		lastCompleted = latest;
	}

	// A completion can immediately drain the next upload. Keep its measurement visible.
	Snapshot snapshot() { return lastCompleted; }
	long uploadId() { return latest.uploads(); }

	void event(String kind, long revision, long requestId, boolean reading, boolean writing,
		long durationMs, long callbackQueueMs) {
		if (!enabled) return;
		if (events.size() == 128) events.removeFirst();
		events.addLast(new Event(++eventSequence, kind, System.currentTimeMillis(), revision, requestId,
			reading, writing, durationMs, callbackQueueMs));
	}

	List<Event> drainEvents() {
		List<Event> result = List.copyOf(events);
		events.clear();
		return result;
	}

	void reset() {
		queuedAt = observedAt = readWait = writeWait = refreshWait = tickGap = previousTick = 0;
		blocker = "idle";
		latest = new Snapshot(0, 0, 0, 0, 0, 0, 0, 0, "idle", 0);
		lastCompleted = latest;
		events.clear();
	}

	public record Event(long sequence, String kind, long atMs, long revision, long requestId,
		boolean readPending, boolean uploadPending, long durationMs, long callbackQueueMs) { }

	public record Snapshot(long uploads, long queuedMs, long refreshBlockedMs, long uploadBlockedMs,
		long refreshDueMs, long maxTickGapMs, long requestMs, long callbackQueueMs, String lastBlocker, long revision) { }
}
