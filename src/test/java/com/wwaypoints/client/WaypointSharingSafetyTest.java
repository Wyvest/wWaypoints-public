package com.wwaypoints.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaypointSharingSafetyTest {
	private static JsonObject snapshot(String item) {
		return JsonParser.parseString("{\"items\":[" + item + "]}").getAsJsonObject();
	}

	@Test void acceptsCurrentAndLegacyBlockPositions() {
		assertDoesNotThrow(() -> WaypointSharingSafety.validate(snapshot("{\"blocks\":[[1,2,3],{\"pos\":[1,2,3]},{\"x\":1,\"y\":2,\"z\":3}]}")));
	}

	@Test void rejectsInvalidCoordinatesWithoutMutatingLocalData() {
		for (String position : new String[] {"[2147483648,0,0]", "[1.5,0,0]", "[null,0,0]", "[\"1\",0,0]", "[0,0]"}) {
			JsonObject payload = snapshot("{\"type\":\"clump\",\"blocks\":[" + position + "]}");
			WaypointManager manager = new WaypointManager();
			assertNull(WaypointSharingCodec.importOneTime(manager, payload, "invalid"));
			assertTrue(manager.getWaypoints().isEmpty());
		}
	}

	@Test void protectsAllUploadFieldNamesAndReceiveReplacement() {
		JsonObject bad = snapshot("{\"blocks\":[[0,0]]}");
		for (String key : new String[] {"waypoint", "folder", "folder_snapshot"}) {
			JsonObject body = new JsonObject();
			body.add(key, bad);
			assertThrows(IllegalArgumentException.class, () -> WaypointSharingSafety.validateRequest(body));
		}
		WaypointManager manager = new WaypointManager();
		Waypoint existing = manager.createWaypointWithId("existing", net.minecraft.core.BlockPos.ZERO, "Keep", 0xFFFFFF,
			"minecraft:stone", false, Waypoint.Type.FOLDER);
		assertNull(WaypointSharingCodec.replaceSharedFolder(manager, "existing", bad));
		assertSame(existing, manager.getById("existing"));
		assertDoesNotThrow(() -> WaypointSharingSafety.validateRequest(null));
	}

	@Test void rejectsOversizeBytesDeepTreesAndModelComplexity() {
		JsonObject large = snapshot("{}");
		large.addProperty("name", "a".repeat(WaypointSharingSafety.MAX_SNAPSHOT_BYTES));
		assertThrows(IllegalArgumentException.class, () -> WaypointSharingSafety.validate(large));
		JsonObject deep = snapshot("{}");
		JsonObject node = deep;
		for (int i = 0; i < 66; i++) { JsonObject child = new JsonObject(); node.add("child", child); node = child; }
		assertThrows(IllegalArgumentException.class, () -> WaypointSharingSafety.validate(deep));
		String box = "{\"minX\":0,\"minY\":0,\"minZ\":0,\"maxX\":1,\"maxY\":1,\"maxZ\":1}";
		String model = "{\"blockModelShape\":{\"boxes\":[" + (box + ",").repeat(63) + box + "]}}";
		assertDoesNotThrow(() -> WaypointSharingSafety.validate(snapshot(model)));
		JsonObject tooMany = JsonParser.parseString("{\"items\":[" + (model + ",").repeat(32) + model + "]}").getAsJsonObject();
		assertThrows(IllegalArgumentException.class, () -> WaypointSharingSafety.validate(tooMany));
	}
}
