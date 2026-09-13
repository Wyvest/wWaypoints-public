package com.wwaypoints.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Lossless bounded storage compression; runtime members remain expanded. */
final class ClumpCuboidCodec {
	static final int MAX_MEMBERS = 10_000;
	static final long MAX_EXPANDED_BYTES = 16L * 1024 * 1024;
	private static final int MIN_HORIZONTAL = -33_554_432;
	private static final int MAX_HORIZONTAL = 33_554_431;
	private static final int MIN_Y = -2048;
	private static final int MAX_Y = 2047;

	private ClumpCuboidCodec() {}

	static JsonObject encode(JsonArray blocks) {
		if (blocks == null || blocks.size() > MAX_MEMBERS) throw invalid("Too many clump members");
		TreeMap<Position, JsonObject> remaining = new TreeMap<>();
		for (JsonElement element : blocks) {
			JsonObject block = object(element, "block");
			Position pos = position(block.get("pos"));
			if (remaining.put(pos, block) != null) throw invalid("Duplicate clump position");
		}
		JsonArray fallback = new JsonArray();
		JsonArray cuboids = new JsonArray();
		while (!remaining.isEmpty()) {
			Map.Entry<Position, JsonObject> first = remaining.firstEntry();
			Position a = first.getKey();
			JsonObject properties = first.getValue().deepCopy();
			properties.remove("pos");
			if (specialShape(properties)) {
				fallback.add(remaining.remove(a).deepCopy());
				continue;
			}
			int x = a.x, y = a.y, z = a.z;
			while (x < MAX_HORIZONTAL && matches(remaining, new Position(x + 1, y, z), properties)) x++;
			while (y < MAX_Y && planeMatches(remaining, a.x, x, y + 1, y + 1, z, properties)) y++;
			while (z < MAX_HORIZONTAL && planeMatches(remaining, a.x, x, a.y, y, z + 1, properties)) z++;
			if (x == a.x && y == a.y && z == a.z) {
				fallback.add(remaining.remove(a).deepCopy());
				continue;
			}
			JsonObject box = new JsonObject();
			box.add("a", a.json());
			box.add("b", new Position(x, y, z).json());
			box.add("properties", properties);
			cuboids.add(box);
			for (int xx = a.x; xx <= x; xx++) {
				for (int yy = a.y; yy <= y; yy++) {
					for (int zz = a.z; zz <= z; zz++) remaining.remove(new Position(xx, yy, zz));
				}
			}
		}
		JsonObject result = new JsonObject();
		result.add("blocks", fallback);
		result.add("cuboids", cuboids);
		validateSize(result);
		return result;
	}

	static JsonArray decode(JsonObject item) {
		validateSize(item);
		if (item == null) throw invalid("Missing clump");
		JsonArray blocks = array(item, "blocks");
		JsonArray cuboids = array(item, "cuboids");
		if (blocks.size() > MAX_MEMBERS || cuboids.size() > MAX_MEMBERS) throw invalid("Too many clump entries");
		JsonArray result = new JsonArray();
		Set<Position> occupied = new HashSet<>();
		for (JsonElement element : blocks) {
			JsonObject block = object(element, "block");
			add(result, occupied, position(block.get("pos")), block);
		}
		for (JsonElement element : cuboids) {
			JsonObject box = object(element, "cuboid");
			Position a = position(box.get("a")), b = position(box.get("b"));
			if (a.x > b.x || a.y > b.y || a.z > b.z) throw invalid("Reversed cuboid bounds");
			// Bound each multiplication before performing it, including hostile full-range coordinates.
			long volume = 1;
			for (long extent : new long[]{(long) b.x - a.x + 1, (long) b.y - a.y + 1, (long) b.z - a.z + 1}) {
				if (extent > (MAX_MEMBERS - result.size()) / volume) throw invalid("Too many expanded clump members");
				volume *= extent;
			}
			JsonObject properties = object(box.get("properties"), "cuboid properties");
			if (properties.has("pos") || specialShape(properties)) throw invalid("Invalid cuboid properties");
			for (int x = a.x; x <= b.x; x++) {
				for (int y = a.y; y <= b.y; y++) {
					for (int z = a.z; z <= b.z; z++) {
						Position pos = new Position(x, y, z);
						JsonObject block = properties.deepCopy();
						block.add("pos", pos.json());
						add(result, occupied, pos, block);
					}
				}
			}
		}
		return result;
	}

	/** Preflight the full expansion before allocating any represented blocks. */
	static long[] validateSize(JsonObject item) {
		long count = 0, bytes = 0;
		for (JsonElement block : array(item, "blocks")) {
			position(object(block, "block").get("pos"));
			count++;
			bytes += block.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
		}
		for (JsonElement element : array(item, "cuboids")) {
			JsonObject box = object(element, "cuboid");
			Position a = position(box.get("a")), b = position(box.get("b"));
			long volume = 1;
			for (long extent : new long[]{(long)b.x-a.x+1, (long)b.y-a.y+1, (long)b.z-a.z+1}) {
				if (extent <= 0 || extent > MAX_MEMBERS / volume) throw invalid("Invalid or oversized cuboid");
				volume *= extent;
			}
			JsonObject properties = object(box.get("properties"), "cuboid properties");
			if (properties.has("pos") || specialShape(properties)) throw invalid("Invalid cuboid properties");
			long perBlock = properties.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length + 64L;
			if (volume > (MAX_EXPANDED_BYTES - bytes) / perBlock) throw invalid("Clump expands beyond 16 MiB");
			count += volume;
			bytes += volume * perBlock;
		}
		if (count > MAX_MEMBERS || bytes > MAX_EXPANDED_BYTES) throw invalid("Oversized expanded clump");
		return new long[]{count, bytes};
	}

	private static boolean planeMatches(Map<Position, JsonObject> members, int minX, int maxX, int minY, int maxY, int z, JsonObject properties) {
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				if (!matches(members, new Position(x, y, z), properties)) return false;
			}
		}
		return true;
	}

	private static boolean specialShape(JsonObject properties) {
		if (!properties.has("blockModelShape")) return false;
		JsonElement raw = properties.get("blockModelShape");
		if (!raw.isJsonObject()) return true;
		JsonElement boxes = raw.getAsJsonObject().get("boxes");
		if (boxes == null || !boxes.isJsonArray() || boxes.getAsJsonArray().size() != 1
			|| !boxes.getAsJsonArray().get(0).isJsonObject()) return true;
		JsonObject box = boxes.getAsJsonArray().get(0).getAsJsonObject();
		for (String axis : new String[]{"X", "Y", "Z"}) {
			for (String bound : new String[]{"min", "max"}) {
				JsonElement value = box.get(bound + axis);
				if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
					|| value.getAsBigDecimal().compareTo(java.math.BigDecimal.valueOf(bound.equals("min") ? 0 : 1)) != 0) return true;
			}
		}
		return false;
	}

	private static boolean matches(Map<Position, JsonObject> members, Position pos, JsonObject properties) {
		JsonObject block = members.get(pos);
		if (block == null || block.size() != properties.size() + 1) return false;
		for (Map.Entry<String, JsonElement> property : properties.entrySet()) {
			JsonElement value = block.get(property.getKey());
			// Gson numeric equality can round distinct decimal values to the same double.
			if (value == null || !property.getValue().toString().equals(value.toString())) return false;
		}
		return true;
	}

	private static void add(JsonArray result, Set<Position> occupied, Position pos, JsonObject block) {
		if (!occupied.add(pos)) throw invalid("Overlapping clump members");
		if (result.size() >= MAX_MEMBERS) throw invalid("Too many expanded clump members");
		result.add(block.deepCopy());
	}

	private static JsonArray array(JsonObject item, String name) {
		if (!item.has(name)) return new JsonArray();
		if (!item.get(name).isJsonArray()) throw invalid("Invalid " + name);
		return item.getAsJsonArray(name);
	}

	private static JsonObject object(JsonElement element, String name) {
		if (element == null || !element.isJsonObject()) throw invalid("Invalid " + name);
		return element.getAsJsonObject();
	}

	private static Position position(JsonElement element) {
		if (element == null || !element.isJsonArray() || element.getAsJsonArray().size() != 3) throw invalid("Invalid position");
		JsonArray coordinates = element.getAsJsonArray();
		return new Position(coordinate(coordinates.get(0), MIN_HORIZONTAL, MAX_HORIZONTAL),
			coordinate(coordinates.get(1), MIN_Y, MAX_Y), coordinate(coordinates.get(2), MIN_HORIZONTAL, MAX_HORIZONTAL));
	}

	private static int coordinate(JsonElement element, int min, int max) {
		try {
			if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) throw invalid("Non-numeric coordinate");
			int value = element.getAsBigDecimal().intValueExact();
			if (value < min || value > max) throw invalid("Coordinate outside packed BlockPos range");
			return value;
		} catch (ArithmeticException | NumberFormatException exception) {
			throw invalid("Non-integral or out-of-range coordinate");
		}
	}

	private static IllegalArgumentException invalid(String message) {
		return new IllegalArgumentException(message);
	}

	private record Position(int x, int y, int z) implements Comparable<Position> {
		@Override public int compareTo(Position other) {
			int compare = Integer.compare(x, other.x);
			if (compare == 0) compare = Integer.compare(y, other.y);
			return compare == 0 ? Integer.compare(z, other.z) : compare;
		}
		JsonArray json() {
			JsonArray array = new JsonArray();
			array.add(x); array.add(y); array.add(z);
			return array;
		}
	}
}
