package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.WaypointStorageV10Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/** Rebases unacknowledged edits by stable item identity; competing field edits keep the remote value. */
final class PartyEditRebase {
	private String partyId = "";
	private long contextEpoch;
	private JsonObject baseline;
	/** Uploads the backend has neither confirmed nor refused, oldest first. */
	private final List<JsonObject> sent = new ArrayList<>();
	private static final int MAX_SENT = 4;

	void clear() { baseline = null; partyId = ""; contextEpoch = 0L; sent.clear(); }

	void acknowledged(String id, long epoch, JsonObject payload) {
		partyId = id;
		contextEpoch = epoch;
		baseline = payload.deepCopy();
		sent.clear();
	}

	/** An upload is on its way: until it is acknowledged, a remote value equal to it is this player's own. */
	void sending(JsonObject payload) {
		if (sent.size() >= MAX_SENT) sent.remove(0);
		sent.add(payload.deepCopy());
	}

	/** The backend refused the newest upload, so nothing of it can come back from there. */
	void refused() { if (!sent.isEmpty()) sent.remove(sent.size() - 1); }

	Checkpoint checkpoint() {
		return baseline == null ? null : new Checkpoint(partyId, contextEpoch, baseline.deepCopy(), List.copyOf(sent));
	}

	void restore(Checkpoint checkpoint) {
		if (checkpoint == null) clear();
		else {
			acknowledged(checkpoint.partyId(), checkpoint.contextEpoch(), checkpoint.payload());
			sent.addAll(checkpoint.sent());
		}
	}

	record Checkpoint(String partyId, long contextEpoch, JsonObject payload, List<JsonObject> sent) { }

	JsonObject rebase(String id, long epoch, JsonObject local, JsonObject remote) {
		if (baseline == null || !partyId.equals(id) || contextEpoch != epoch) return null;
		JsonObject merged = merge(baseline, sent, local, remote);
		return SharingWireJson.equivalent(merged, remote) ? null : merged;
	}

	static JsonObject merge(JsonObject base, JsonObject local, JsonObject remote) {
		return merge(base, List.of(), local, remote);
	}

	/** {@code sent} holds this player's own uploads that may or may not be part of {@code remote}. */
	static JsonObject merge(JsonObject base, List<JsonObject> sent, JsonObject local, JsonObject remote) {
		boolean compact = compactFormat(base) | compactFormat(local) | compactFormat(remote);
		Map<String, JsonElement> before = items(base), ours = items(local), theirs = items(remote);
		List<Map<String, JsonElement>> own = sent.stream().map(PartyEditRebase::items).toList();
		Map<String, JsonElement> merged = mergeEntries(before, own, ours, theirs);
		// Membership is a single-parent relationship. Concurrent moves must not
		// attach one item to two containers, even when their arrays merged cleanly.
		Map<String, String> oldParents = parents(before), localParents = parents(ours), remoteParents = parents(theirs);
		List<Map<String, String>> ownParents = own.stream().map(PartyEditRebase::parents).toList();
		Map<String, String> chosenParents = new LinkedHashMap<>();
		for (String id : merged.keySet()) {
			String oldParent = oldParents.get(id), localParent = localParents.get(id), remoteParent = remoteParents.get(id);
			boolean movedByOthers = !Objects.equals(oldParent, remoteParent)
				&& ownParents.stream().noneMatch(parents -> Objects.equals(parents.get(id), remoteParent));
			String chosen = !ours.containsKey(id) || movedByOthers ? remoteParent : localParent;
			if (chosen != null) chosenParents.put(id, chosen);
		}
		for (Map.Entry<String, JsonElement> entry : merged.entrySet()) {
			JsonObject item = entry.getValue().getAsJsonObject();
			if (!item.has("members") || !item.get("members").isJsonArray()) continue;
			JsonArray members = new JsonArray();
			Set<String> included = new LinkedHashSet<>();
			for (JsonElement member : item.getAsJsonArray("members")) {
				String child = member.getAsString();
				if (entry.getKey().equals(chosenParents.get(child)) && merged.containsKey(child) && included.add(child)) members.add(child);
			}
			item.add("members", members);
		}
		// A remotely deleted container wins over edits beneath that container.
		// Do not leak the now-unreachable children into the top-level local list.
		String root = theirs.keySet().stream().findFirst().orElse("");
		Set<String> reachable = reachable(root, merged);
		JsonArray output = new JsonArray();
		for (Map.Entry<String, JsonElement> entry : merged.entrySet()) if (reachable.contains(entry.getKey())) output.add(entry.getValue());
		JsonObject result = remote.deepCopy();
		result.add("items", output);
		result.remove("v11Clumps");
		if (compact) WaypointSharingCodec.compactSnapshot(result);
		return result;
	}

	private static boolean compactFormat(JsonObject snapshot) {
		if (!snapshot.has("format")) return false;
		JsonElement format = snapshot.get("format");
		if (!format.isJsonPrimitive() || !format.getAsJsonPrimitive().isNumber()
			|| (!"10".equals(format.getAsString()) && !"11".equals(format.getAsString())))
			throw new IllegalArgumentException("Unsupported party snapshot format");
		return format.getAsInt() == 11;
	}

	private static Map<String, JsonElement> mergeEntries(Map<String, JsonElement> base, List<Map<String, JsonElement>> own,
		Map<String, JsonElement> local, Map<String, JsonElement> remote) {
		Map<String, JsonElement> result = new LinkedHashMap<>();
		Set<String> keys = new LinkedHashSet<>(remote.keySet());
		keys.addAll(local.keySet());
		for (String key : keys) {
			JsonElement merged = mergeValue(base.get(key), children(own, entries -> entries.get(key)), local.get(key), remote.get(key), "");
			if (merged != null) result.put(key, merged);
		}
		return result;
	}

	/** Unlike List.of, keeps nulls: a value missing from an upload is one this player had removed. */
	private static <T> List<JsonElement> children(List<T> own, Function<T, JsonElement> child) {
		if (own.isEmpty()) return List.of();
		List<JsonElement> result = new ArrayList<>(own.size());
		for (T value : own) result.add(child.apply(value));
		return result;
	}

	private static JsonElement mergeValue(JsonElement base, List<JsonElement> own, JsonElement local, JsonElement remote, String key) {
		// The remote value came from this player's own unacknowledged upload: anything since is newer.
		for (JsonElement value : own)
			if (SharingWireJson.equivalent(value, remote) && !SharingWireJson.equivalent(base, value)) return copy(local);
		if (SharingWireJson.equivalent(base, local)) return copy(remote);
		if (SharingWireJson.equivalent(base, remote)) return copy(local);
		if (local == null || remote == null) return copy(remote);
		if ((base == null || base.isJsonObject()) && local.isJsonObject() && remote.isJsonObject()) {
			JsonObject before = base == null ? new JsonObject() : base.getAsJsonObject(), ours = local.getAsJsonObject(), theirs = remote.getAsJsonObject();
			JsonObject result = new JsonObject();
			List<JsonElement> ownObjects = own.stream().filter(value -> value != null && value.isJsonObject()).toList();
			Set<String> keys = new LinkedHashSet<>(theirs.keySet());
			keys.addAll(ours.keySet());
			for (String property : keys) {
				JsonElement value = mergeValue(before.get(property), children(ownObjects, object -> object.getAsJsonObject().get(property)), ours.get(property), theirs.get(property), property);
				if (value != null) result.add(property, value);
			}
			if (ours.has("sharingEdit") && !SharingWireJson.equivalent(withoutAttribution(result), withoutAttribution(theirs))) {
				result.add("sharingEdit", ours.get("sharingEdit").deepCopy());
			}
			return result;
		}
		if ((base == null || base.isJsonArray()) && local.isJsonArray() && remote.isJsonArray()) {
			List<JsonElement> ownArrays = own.stream().filter(value -> value != null && value.isJsonArray()).toList();
			if ("members".equals(key)) return mergeArray(base == null ? new JsonArray() : base.getAsJsonArray(), ownArrays, local.getAsJsonArray(), remote.getAsJsonArray(), false);
			if ("blocks".equals(key)) return mergeArray(base == null ? new JsonArray() : base.getAsJsonArray(), ownArrays, local.getAsJsonArray(), remote.getAsJsonArray(), true);
		}
		return copy(remote);
	}

	private static JsonArray mergeArray(JsonArray base, List<JsonElement> own, JsonArray local, JsonArray remote, boolean blocks) {
		Map<String, JsonElement> merged = mergeEntries(index(base, blocks),
			own.stream().map(value -> index(value.getAsJsonArray(), blocks)).toList(), index(local, blocks), index(remote, blocks));
		JsonArray result = new JsonArray();
		merged.values().forEach(result::add);
		return result;
	}

	private static Map<String, JsonElement> index(JsonArray values, boolean blocks) {
		Map<String, JsonElement> result = new LinkedHashMap<>();
		for (JsonElement value : values) {
			JsonElement identity = blocks && value.isJsonObject() ? value.getAsJsonObject().get("pos") : value;
			if (identity != null) result.put(identity.toString(), value);
		}
		return result;
	}

	private static Map<String, JsonElement> items(JsonObject snapshot) {
		Map<String, JsonElement> result = new LinkedHashMap<>();
		// Merge positions, never cuboid partitions: equivalent blocks can have different boxes.
		JsonArray items = WaypointStorageV10Reader.expandedItems(snapshot);
		if (items != null) for (JsonElement value : items) {
			if (value.isJsonObject() && value.getAsJsonObject().has("id")) result.put(value.getAsJsonObject().get("id").getAsString(), value);
		}
		return result;
	}

	private static Map<String, String> parents(Map<String, JsonElement> items) {
		Map<String, String> result = new LinkedHashMap<>();
		items.forEach((id, value) -> {
			JsonObject item = value.getAsJsonObject();
			JsonArray members = item.has("members") && item.get("members").isJsonArray() ? item.getAsJsonArray("members") : null;
			if (members != null) for (JsonElement member : members) result.putIfAbsent(member.getAsString(), id);
		});
		return result;
	}

	private static Set<String> reachable(String root, Map<String, JsonElement> items) {
		Set<String> visited = new LinkedHashSet<>();
		ArrayDeque<String> pending = new ArrayDeque<>();
		pending.add(root);
		while (!pending.isEmpty()) {
			String id = pending.removeFirst();
			if (!items.containsKey(id) || !visited.add(id)) continue;
			JsonObject item = items.get(id).getAsJsonObject();
			if (item.has("members") && item.get("members").isJsonArray()) {
				for (JsonElement member : item.getAsJsonArray("members")) pending.add(member.getAsString());
			}
		}
		return visited;
	}

	private static JsonObject withoutAttribution(JsonObject value) {
		JsonObject result = value.deepCopy();
		result.remove("sharingEdit");
		return result;
	}

	private static JsonElement copy(JsonElement value) { return value == null ? null : value.deepCopy(); }
}
