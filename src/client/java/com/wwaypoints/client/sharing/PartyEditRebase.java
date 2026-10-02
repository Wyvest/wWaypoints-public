package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.WaypointStorageV10Reader;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Rebases unacknowledged edits by stable item identity; competing field edits keep the remote value. */
final class PartyEditRebase {
	private String partyId = "";
	private long contextEpoch;
	private JsonObject baseline;

	void clear() { baseline = null; partyId = ""; contextEpoch = 0L; }

	void acknowledged(String id, long epoch, JsonObject payload) {
		partyId = id;
		contextEpoch = epoch;
		baseline = payload.deepCopy();
	}

	Checkpoint checkpoint() {
		return baseline == null ? null : new Checkpoint(partyId, contextEpoch, baseline.deepCopy());
	}

	void restore(Checkpoint checkpoint) {
		if (checkpoint == null) clear();
		else acknowledged(checkpoint.partyId(), checkpoint.contextEpoch(), checkpoint.payload());
	}

	record Checkpoint(String partyId, long contextEpoch, JsonObject payload) { }

	JsonObject rebase(String id, long epoch, JsonObject local, JsonObject remote) {
		if (baseline == null || !partyId.equals(id) || contextEpoch != epoch) return null;
		JsonObject merged = merge(baseline, local, remote);
		return SharingWireJson.equivalent(merged, remote) ? null : merged;
	}

	static JsonObject merge(JsonObject base, JsonObject local, JsonObject remote) {
		boolean compact = compactFormat(base) | compactFormat(local) | compactFormat(remote);
		Map<String, JsonElement> before = items(base), ours = items(local), theirs = items(remote);
		Map<String, JsonElement> merged = mergeEntries(before, ours, theirs);
		// Membership is a single-parent relationship. Concurrent moves must not
		// attach one item to two containers, even when their arrays merged cleanly.
		Map<String, String> oldParents = parents(before), localParents = parents(ours), remoteParents = parents(theirs);
		Map<String, String> chosenParents = new LinkedHashMap<>();
		for (String id : merged.keySet()) {
			String oldParent = oldParents.get(id), localParent = localParents.get(id), remoteParent = remoteParents.get(id);
			String chosen = !ours.containsKey(id) || !Objects.equals(oldParent, remoteParent) ? remoteParent : localParent;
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

	private static Map<String, JsonElement> mergeEntries(Map<String, JsonElement> base,
		Map<String, JsonElement> local, Map<String, JsonElement> remote) {
		Map<String, JsonElement> result = new LinkedHashMap<>();
		Set<String> keys = new LinkedHashSet<>(remote.keySet());
		keys.addAll(local.keySet());
		for (String key : keys) {
			JsonElement merged = mergeValue(base.get(key), local.get(key), remote.get(key), "");
			if (merged != null) result.put(key, merged);
		}
		return result;
	}

	private static JsonElement mergeValue(JsonElement base, JsonElement local, JsonElement remote, String key) {
		if (SharingWireJson.equivalent(base, local)) return copy(remote);
		if (SharingWireJson.equivalent(base, remote)) return copy(local);
		if (local == null || remote == null) return copy(remote);
		if ((base == null || base.isJsonObject()) && local.isJsonObject() && remote.isJsonObject()) {
			JsonObject before = base == null ? new JsonObject() : base.getAsJsonObject(), ours = local.getAsJsonObject(), theirs = remote.getAsJsonObject();
			JsonObject result = new JsonObject();
			Set<String> keys = new LinkedHashSet<>(theirs.keySet());
			keys.addAll(ours.keySet());
			for (String property : keys) {
				JsonElement value = mergeValue(before.get(property), ours.get(property), theirs.get(property), property);
				if (value != null) result.add(property, value);
			}
			if (ours.has("sharingEdit") && !SharingWireJson.equivalent(withoutAttribution(result), withoutAttribution(theirs))) {
				result.add("sharingEdit", ours.get("sharingEdit").deepCopy());
			}
			return result;
		}
		if ((base == null || base.isJsonArray()) && local.isJsonArray() && remote.isJsonArray()) {
			if ("members".equals(key)) return mergeArray(base == null ? new JsonArray() : base.getAsJsonArray(), local.getAsJsonArray(), remote.getAsJsonArray(), false);
			if ("blocks".equals(key)) return mergeArray(base == null ? new JsonArray() : base.getAsJsonArray(), local.getAsJsonArray(), remote.getAsJsonArray(), true);
		}
		return copy(remote);
	}

	private static JsonArray mergeArray(JsonArray base, JsonArray local, JsonArray remote, boolean blocks) {
		Map<String, JsonElement> merged = mergeEntries(index(base, blocks), index(local, blocks), index(remote, blocks));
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
