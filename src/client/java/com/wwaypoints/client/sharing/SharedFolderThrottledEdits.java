package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Keeps the acknowledged tree behind edits delayed by server backpressure. */
final class SharedFolderThrottledEdits {
	private final Map<String, Baseline> baselines = new HashMap<>();
	private final Set<String> throttled = new HashSet<>();
	private final Set<String> notified = new HashSet<>();

	void clear() { baselines.clear(); throttled.clear(); notified.clear(); }
	void remove(String id) { baselines.remove(id); throttled.remove(id); notified.remove(id); }
	void retain(Set<String> ids) { baselines.keySet().retainAll(ids); throttled.retainAll(ids); notified.retainAll(ids); }
	void settled(String id) { throttled.remove(id); notified.remove(id); }
	void throttled(String id) { throttled.add(id); }

	boolean failed(String id, Throwable error) {
		if (error == null || !SharingRetryBackoff.isThrottled(error)) return false;
		throttled(id);
		// Preserve newer local edits even when the failed response leaves the commit ambiguous,
		// but let the caller fetch the authoritative revision before publishing again.
		return SharingRetryBackoff.rejectedBeforeCommit(error);
	}

	void acknowledged(String id, long revision, JsonObject snapshot) {
		baselines.put(id, new Baseline(revision, snapshot.deepCopy()));
	}

	/** A first read can establish the base for edits loaded from disk. */
	void observed(String id, long revision, JsonObject snapshot) {
		Baseline baseline = baselines.get(id);
		if (baseline == null || baseline.revision() != revision) acknowledged(id, revision, snapshot);
	}

	JsonObject rebase(String id, long revision, JsonObject local, JsonObject remote) {
		Baseline baseline = baselines.get(id);
		if (!throttled.contains(id) || baseline == null || baseline.revision() != revision) return null;
		// Read the current tree, not the failed request: edits made in flight also survive.
		return PartyEditRebase.merge(baseline.snapshot(), local, remote);
	}

	boolean unresolved(String id, long revision, Runnable notify) {
		Baseline baseline = baselines.get(id);
		if (!throttled.contains(id) || baseline != null && baseline.revision() == revision) return false;
		// A saved hash cannot reconstruct an old snapshot after reconnect. Never guess a merge or erase edits.
		if (notified.add(id)) notify.run();
		return true;
	}

	private record Baseline(long revision, JsonObject snapshot) { }
}
