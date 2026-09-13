package com.wwaypoints.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;

/** Network-only validation. Local storage remains untouched, including oversized local clumps. */
public final class WaypointSharingSafety {
	public static final int MAX_CLUMP_BLOCKS = 1_000_000;
	public static final int MAX_SNAPSHOT_BLOCKS = 1_000_000;
	public static final int MAX_SNAPSHOT_BYTES = 1_048_576;
	public static final int MAX_SHAPE_BOXES = 64;
	public static final int MAX_SNAPSHOT_SHAPE_BOXES = 2_048;
	private static final int MAX_DEPTH = 64;

	private WaypointSharingSafety() {}

	public static boolean acceptsIncoming(JsonObject snapshot) {
		try {
			validate(snapshot);
			return true;
		} catch (RuntimeException error) {
			// Import callers use null to preserve the current tree and avoid acknowledging a new revision.
			com.wwaypoints.WaypointsMod.LOGGER.warn("Rejected unsafe sharing snapshot: {}", error.getMessage());
			return false;
		}
	}

	public static void validateRequest(JsonObject body) {
		if (body == null) return;
		for (String key : new String[] {"waypoint", "folder", "folder_snapshot"}) {
			if (body.has(key)) {
				if (!body.get(key).isJsonObject()) throw invalid("Invalid shared snapshot.");
				validate(body.getAsJsonObject(key));
			}
		}
	}

	public static void validate(JsonObject snapshot) {
		if (snapshot == null || !boundedDepth(snapshot, 0)) throw invalid("Shared snapshot is nested too deeply.");
		if (snapshot.has("v11Clumps")) throw invalid("Disk-only clumps are not a sharing payload.");
		if (snapshot.toString().getBytes(StandardCharsets.UTF_8).length > MAX_SNAPSHOT_BYTES)
			throw invalid("Shared snapshot exceeds the 1 MiB transfer limit. Split the selection into smaller sends.");
		JsonElement rawItems = snapshot.get("items");
		if (rawItems == null || !rawItems.isJsonArray()) throw invalid("Invalid shared item list.");
		int total = 0;
		int boxes = 0;
		long expandedBytes = 0;
		for (JsonElement rawItem : rawItems.getAsJsonArray()) {
			if (!rawItem.isJsonObject()) throw invalid("Invalid shared item.");
			JsonObject item = rawItem.getAsJsonObject();
			validatePosition(item, false);
			boxes += validateShape(item);
			if (item.has("cuboids")) {
				if (!snapshot.has("format") || snapshot.get("format").getAsInt() != 11
					|| !"clump".equals(item.get("type").getAsString())) throw invalid("Invalid compact sharing format.");
				long[] size = ClumpCuboidCodec.validateSize(item);
				if (size[0] > MAX_SNAPSHOT_BLOCKS - total) throw invalid("Too many shared blocks.");
				total += (int) size[0];
				expandedBytes += size[1];
				if (expandedBytes > ClumpCuboidCodec.MAX_EXPANDED_BYTES) throw invalid("Shared snapshot expands beyond 16 MiB.");
			}
			JsonElement rawBlocks = item.get("blocks");
			if (rawBlocks == null) continue;
			if (!rawBlocks.isJsonArray()) throw invalid("Invalid shared clump blocks.");
			JsonArray blocks = rawBlocks.getAsJsonArray();
			if (blocks.size() > MAX_CLUMP_BLOCKS || (!item.has("cuboids") && blocks.size() > MAX_SNAPSHOT_BLOCKS - total))
				throw invalid("Sharing supports at most 1,000,000 clump blocks per snapshot; the 1 MiB limit also applies.");
			if (!item.has("cuboids")) {
				total += blocks.size();
				expandedBytes += blocks.toString().getBytes(StandardCharsets.UTF_8).length;
			}
			for (JsonElement block : blocks) {
				if (block.isJsonArray()) validateCoordinates(block.getAsJsonArray());
				else if (block.isJsonObject()) {
					validatePosition(block.getAsJsonObject(), true);
					boxes += validateShape(block.getAsJsonObject());
				}
				else throw invalid("Invalid shared clump block.");
				if (boxes > MAX_SNAPSHOT_SHAPE_BOXES) throw invalid("Shared snapshot exceeds 2,048 custom model boxes. Split the selection.");
			}
		}
		if (boxes > MAX_SNAPSHOT_SHAPE_BOXES) throw invalid("Shared snapshot exceeds 2,048 custom model boxes. Split the selection.");
		if (expandedBytes > ClumpCuboidCodec.MAX_EXPANDED_BYTES) throw invalid("Shared snapshot expands beyond 16 MiB.");
		// Only check overlaps after the entire snapshot passes the aggregate allocation budget.
		for (JsonElement rawItem : rawItems.getAsJsonArray()) {
			JsonObject item = rawItem.getAsJsonObject();
			if (item.has("cuboids")) ClumpCuboidCodec.decode(item);
		}
	}

	private static int validateShape(JsonObject object) {
		JsonElement raw = object.get("blockModelShape");
		if (raw == null || raw.isJsonNull()) return 0;
		if (!raw.isJsonObject()) throw invalid("Invalid shared block model.");
		JsonElement rawBoxes = raw.getAsJsonObject().get("boxes");
		if (rawBoxes == null || rawBoxes.isJsonNull()) return 0;
		if (!rawBoxes.isJsonArray()) throw invalid("Invalid shared block model boxes.");
		JsonArray boxes = rawBoxes.getAsJsonArray();
		if (boxes.size() > MAX_SHAPE_BOXES) throw invalid("A shared block model may contain at most 64 boxes.");
		for (JsonElement box : boxes) {
			if (!box.isJsonObject()) throw invalid("Invalid shared block model box.");
			for (String axis : new String[] {"X", "Y", "Z"}) {
				double min = shapeNumber(box.getAsJsonObject().get("min" + axis));
				double max = shapeNumber(box.getAsJsonObject().get("max" + axis));
				if (min >= max) throw invalid("Shared block model bounds must increase within the block.");
			}
		}
		// Stored full cubes use the merged cube renderer, not the quadratic model-outline path.
		if (boxes.size() == 1) {
			JsonObject box = boxes.get(0).getAsJsonObject();
			boolean cube = true;
			for (String axis : new String[] {"X", "Y", "Z"}) cube &= box.get("min" + axis).getAsDouble() == 0 && box.get("max" + axis).getAsDouble() == 1;
			if (cube) return 0;
		}
		return boxes.size();
	}

	private static double shapeNumber(JsonElement value) {
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw invalid("Invalid shared model coordinate.");
		double result = value.getAsDouble();
		if (!Double.isFinite(result) || result < 0 || result > 1) throw invalid("Shared model coordinates must be finite and within 0..1.");
		return result;
	}

	private static boolean boundedDepth(JsonElement element, int depth) {
		if (depth > MAX_DEPTH) return false;
		if (element.isJsonObject()) {
			for (var entry : element.getAsJsonObject().entrySet()) if (!boundedDepth(entry.getValue(), depth + 1)) return false;
		} else if (element.isJsonArray()) {
			for (JsonElement child : element.getAsJsonArray()) if (!boundedDepth(child, depth + 1)) return false;
		}
		return true;
	}

	private static void validatePosition(JsonObject object, boolean block) {
		if (object.has("pos")) {
			if (!object.get("pos").isJsonArray()) throw invalid("Invalid shared block position.");
			validateCoordinates(object.getAsJsonArray("pos"));
		} else if (block) {
			// Version 10 also accepts legacy object members with x/y/z instead of pos.
			for (String axis : new String[] {"x", "y", "z"}) {
				if (object.has(axis)) validateCoordinate(object.get(axis));
			}
		}
	}

	private static void validateCoordinates(JsonArray coordinates) {
		if (coordinates.size() != 3) throw invalid("Shared block positions need three integer coordinates.");
		for (JsonElement coordinate : coordinates) validateCoordinate(coordinate);
	}

	private static void validateCoordinate(JsonElement coordinate) {
		try {
			if (!coordinate.isJsonPrimitive() || !coordinate.getAsJsonPrimitive().isNumber()) throw new ArithmeticException();
			coordinate.getAsBigDecimal().intValueExact();
		} catch (RuntimeException error) {
			throw invalid("Shared block coordinates must be finite 32-bit integers.");
		}
	}

	private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}
