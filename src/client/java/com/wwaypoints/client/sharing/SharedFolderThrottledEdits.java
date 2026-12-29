package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.WaypointSharingSafety;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Keeps the acknowledged tree behind edits the cloud has not taken yet, so they can be merged with newer ones. */
final class SharedFolderThrottledEdits {
	private final Map<String, Baseline> baselines = new HashMap<>();
	private final Set<String> throttled = new HashSet<>();
	private final Set<String> notified = new HashSet<>();

	void clear() { baselines.clear(); throttled.clear(); notified.clear(); }
	/** The acknowledged trees stay valid for their revision, so edits left behind can still be merged on return. */
	void leftWorld() { throttled.clear(); notified.clear(); }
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

	/**
	 * Whether a guest who is still an Editor comes back to edits the cloud never received. A hash that differs is
	 * not proof: it also covers who edited last, which a restart forgets.
	 */
	boolean resumes(WaypointManager manager, SharingStateStore.FolderState local, SharingApiClient.SharedFolder remote) {
		if (local == null || manager.getById(local.localFolderId()) == null) return false;
		JsonObject tree = WaypointSharingCodec.snapshotFolder(manager, local.localFolderId(), WaypointSharingCodec.appearancePolicy(remote.folder()));
		if (WaypointSharingCodec.hash(tree).equals(local.payloadHash())) return false;
		Baseline baseline = baselines.get(remote.folderId());
		if (baseline != null && baseline.revision() == local.revision()) return true;
		if (remote.revision() != local.revision()) return false;
		JsonObject cloud = WaypointSharingCodec.importedSnapshot(remote.folder());
		if (cloud == null || SharingWireJson.sameItems(tree, cloud)) return false;
		acknowledged(remote.folderId(), remote.revision(), cloud);
		return true;
	}

	JsonObject rebase(String id, long revision, JsonObject local, JsonObject remote) {
		Baseline baseline = baselines.get(id);
		if (baseline == null || baseline.revision() != revision || !WaypointSharingSafety.acceptsIncoming(remote)) return null;
		// Read the current tree, not the failed request: edits made in flight also survive.
		return PartyEditRebase.merge(baseline.snapshot(), local, remote);
	}

	boolean unresolved(String id, long revision, Runnable notify) {
		Baseline baseline = baselines.get(id);
		if (!throttled.contains(id) || baseline != null && baseline.revision() == revision) return false;
		// A saved hash cannot reconstruct an old snapshot after reconnect. Never guess a merge or erase edits.
		paused(id, notify);
		return true;
	}

	void paused(String id, Runnable notify) { if (notified.add(id)) notify.run(); }

	private record Baseline(long revision, JsonObject snapshot) { }
}
