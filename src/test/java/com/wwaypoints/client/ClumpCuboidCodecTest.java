package com.wwaypoints.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ClumpCuboidCodecTest {
	@Test void denseBoxProducesOneRegionAndPreservesEveryProperty() {
		JsonArray blocks = new JsonArray();
		for (int x = -10; x < 10; x++) for (int y = -5; y < 5; y++) for (int z = 0; z < 50; z++) blocks.add(block(x, y, z, 12));
		JsonObject encoded = ClumpCuboidCodec.encode(blocks);
		assertEquals(1, encoded.getAsJsonArray("cuboids").size());
		assertEquals(0, encoded.getAsJsonArray("blocks").size());
		assertEquals(byPosition(blocks), byPosition(ClumpCuboidCodec.decode(encoded)));
		assertTrue(encoded.toString().length() < blocks.toString().length() / 100);
	}

	@Test void irregularShapesAndPropertyDifferencesRoundTripDeterministically() {
		JsonArray blocks = new JsonArray();
		Random random = new Random(871);
		for (int x = 0; x < 12; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 7; z++) {
			if (random.nextBoolean()) blocks.add(block(x, y, z, random.nextInt(3)));
		}
		JsonObject encoded = ClumpCuboidCodec.encode(blocks);
		JsonArray reversed = new JsonArray();
		for (int i = blocks.size() - 1; i >= 0; i--) reversed.add(blocks.get(i));
		assertEquals(encoded, ClumpCuboidCodec.encode(reversed));
		assertEquals(byPosition(blocks), byPosition(ClumpCuboidCodec.decode(encoded)));
	}

	@Test void completeUnknownPropertiesPreventMergingAndModelsAlwaysFallBack() {
		JsonArray blocks = new JsonArray();
		for (int x = 0; x < 4; x++) blocks.add(block(x, 0, 0, 1));
		blocks.get(0).getAsJsonObject().addProperty("futureProperty", true);
		blocks.get(1).getAsJsonObject().addProperty("name", "different");
		blocks.get(2).getAsJsonObject().add("blockModelShape", JsonParser.parseString("{\"boxes\":[[0,0,0,1,0.5,1]]}"));
		blocks.get(3).getAsJsonObject().add("blockModelShape", blocks.get(2).getAsJsonObject().get("blockModelShape").deepCopy());
		JsonObject encoded = ClumpCuboidCodec.encode(blocks);
		assertEquals(0, encoded.getAsJsonArray("cuboids").size());
		assertEquals(blocks.size(), encoded.getAsJsonArray("blocks").size());
		assertEquals(byPosition(blocks), byPosition(ClumpCuboidCodec.decode(encoded)));
	}

	@Test void rejectsOverlapsBetweenRegionsAndFallbackEntries() {
		JsonObject item = region("[0,0,0]", "[2,0,0]");
		item.getAsJsonArray("cuboids").add(item.getAsJsonArray("cuboids").get(0).deepCopy());
		assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(item));
		JsonObject mixed = region("[0,0,0]", "[2,0,0]");
		JsonArray blocks = new JsonArray(); blocks.add(block(1, 0, 0, 3)); mixed.add("blocks", blocks);
		assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(mixed));
		blocks.add(block(1, 0, 0, 3));
		assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.encode(blocks));
	}

	@Test void distinctHighPrecisionPropertiesNeverMerge() {
		JsonArray blocks = new JsonArray();
		JsonObject first = block(0, 0, 0, 1), second = block(1, 0, 0, 1);
		first.add("precise", JsonParser.parseString("0.123456789012345678901"));
		second.add("precise", JsonParser.parseString("0.123456789012345678902"));
		blocks.add(first); blocks.add(second);
		assertEquals(0, ClumpCuboidCodec.encode(blocks).getAsJsonArray("cuboids").size());
	}

	@Test void rejectsHugeVolumesAndAggregateOverLimitBeforeExpansion() {
		assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(region("[-33554432,-2048,-33554432]", "[33554431,2047,33554431]")));
		assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(region("[0,0,0]", "[10000,0,0]")));
		JsonObject item = region("[0,0,0]", "[9999,0,0]");
		JsonArray fallback = new JsonArray(); fallback.add(block(-1, 0, 0, 1)); item.add("blocks", fallback);
		assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(item));
	}

	@Test void rejectsMalformedOrUnpackableCoordinatesAndProperties() {
		for (String point : new String[]{"[0.1,0,0]", "[0,2048,0]", "[33554432,0,0]", "[-33554433,0,0]", "[0,-2049,0]", "[0,0,1e100]", "[\"0\",0,0]", "[null,0,0]", "[0,0]", "true"}) {
			assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(region(point, "[1,1,1]")), point);
		}
		assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(region("[2,0,0]", "[1,0,0]")));
		for (String properties : new String[]{"null", "[]", "{\"pos\":[0,0,0]}", "{\"blockModelShape\":{}}"}) {
			JsonObject item = region("[0,0,0]", "[1,0,0]");
			item.getAsJsonArray("cuboids").get(0).getAsJsonObject().add("properties", JsonParser.parseString(properties));
			assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(item));
		}
	}

	@Test void legacyBlocksAndPackedBoundaryCoordinatesRoundTripWithoutAliasing() {
		JsonArray blocks = new JsonArray();
		blocks.add(block(-33554432, -2048, -33554432, 1));
		blocks.add(block(33554431, 2047, 33554431, 1));
		JsonObject legacy = new JsonObject(); legacy.add("blocks", blocks);
		JsonArray decoded = ClumpCuboidCodec.decode(legacy);
		assertEquals(blocks, decoded);
		decoded.get(0).getAsJsonObject().addProperty("name", "edited");
		assertNotEquals(blocks, decoded);
		assertEquals(byPosition(blocks), byPosition(ClumpCuboidCodec.decode(ClumpCuboidCodec.encode(blocks))));
	}

	private static JsonObject region(String a, String b) {
		return JsonParser.parseString("{\"cuboids\":[{\"a\":" + a + ",\"b\":" + b + ",\"properties\":{\"color\":1}}]}").getAsJsonObject();
	}

	@Test void fullCubeModelMetadataCompressesLosslessly() {
		JsonArray blocks = new JsonArray();
		for (int x = 0; x < 10; x++) {
			JsonObject block = block(x, 0, 0, 1);
			block.add("blockModelShape", JsonParser.parseString("{\"boxes\":[{\"minX\":0,\"minY\":0,\"minZ\":0,\"maxX\":1,\"maxY\":1,\"maxZ\":1}]}"));
			blocks.add(block);
		}
		JsonObject encoded = ClumpCuboidCodec.encode(blocks);
		assertEquals(1, encoded.getAsJsonArray("cuboids").size());
		assertEquals(byPosition(blocks), byPosition(ClumpCuboidCodec.decode(encoded)));
	}

	@Test void rejectsPropertyAmplificationBeforeExpansion() {
		JsonObject item = region("[0,0,0]", "[9999,0,0]");
		item.getAsJsonArray("cuboids").get(0).getAsJsonObject().getAsJsonObject("properties").addProperty("name", "x".repeat(10_000));
		assertThrows(IllegalArgumentException.class, () -> ClumpCuboidCodec.decode(item));
	}

	private static JsonObject block(int x, int y, int z, int color) {
		JsonObject block = new JsonObject();
		JsonArray pos = new JsonArray(); pos.add(x); pos.add(y); pos.add(z); block.add("pos", pos);
		block.addProperty("color", color); block.addProperty("name", "block"); block.addProperty("icon", "minecraft:stone");
		return block;
	}

	private static Map<String, JsonObject> byPosition(JsonArray blocks) {
		Map<String, JsonObject> result = new HashMap<>();
		for (JsonElement block : blocks) result.put(block.getAsJsonObject().get("pos").toString(), block.getAsJsonObject());
		return result;
	}
}
