package com.wwaypoints.client.sharing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.math.BigDecimal;

/** Compares exactly the numeric values serialized on the wire, without widening local floats. */
final class SharingWireJson {
	private SharingWireJson() { }

	static JsonObject copy(JsonObject value) { return JsonParser.parseString(value.toString()).getAsJsonObject(); }

	/** Whether two folder snapshots hold the same waypoints, whoever edited them last. */
	static boolean sameItems(JsonObject left, JsonObject right) {
		return equivalent(withoutAttribution(left), withoutAttribution(right));
	}

	private static JsonObject withoutAttribution(JsonObject snapshot) {
		JsonObject copy = snapshot.deepCopy();
		for (JsonElement item : copy.getAsJsonArray("items")) item.getAsJsonObject().remove("sharingEdit");
		return copy;
	}

	static boolean equivalent(JsonElement left, JsonElement right) {
		if (left == right) return true;
		if (left == null || right == null) return false;
		if (left.isJsonObject() && right.isJsonObject()) {
			var a = left.getAsJsonObject(); var b = right.getAsJsonObject();
			if (!a.keySet().equals(b.keySet())) return false;
			for (String key : a.keySet()) if (!equivalent(a.get(key), b.get(key))) return false;
			return true;
		}
		if (left.isJsonArray() && right.isJsonArray()) {
			var a = left.getAsJsonArray(); var b = right.getAsJsonArray();
			if (a.size() != b.size()) return false;
			for (int i = 0; i < a.size(); i++) if (!equivalent(a.get(i), b.get(i))) return false;
			return true;
		}
		if (left.isJsonPrimitive() && right.isJsonPrimitive()
			&& left.getAsJsonPrimitive().isNumber() && right.getAsJsonPrimitive().isNumber()) {
			try { return new BigDecimal(left.getAsString()).compareTo(new BigDecimal(right.getAsString())) == 0; }
			catch (NumberFormatException invalidWireNumber) { return left.equals(right); }
		}
		return left.equals(right);
	}
}
