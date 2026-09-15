package com.wwaypoints.dev.nativerender;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.BlockModelHighlightGeometry;
import com.wwaypoints.client.BlockModelShape;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Seeds and validates the isolated parity fixture without writing player data. */
public final class NativeWorldRenderScenario {
	private static final Fixture[] FIXTURES = {
		new Fixture("stone", new BlockPos(-4, 65, 0), "STONE", 0xFF2020, "minecraft:stone"),
		new Fixture("glass", new BlockPos(-2, 65, 0), "GLASS", 0x00FFFF, "minecraft:glass"),
		new Fixture("slab", new BlockPos(0, 65, 0), "SLAB", 0x20FF20, "minecraft:oak_slab"),
		new Fixture("stairs", new BlockPos(2, 65, 0), "STAIRS", 0xFF20FF, "minecraft:oak_stairs"),
		new Fixture("snow1", new BlockPos(4, 65, 0), "SNOW 1", 0x2050FF, "minecraft:snow"),
		new Fixture("snow4", new BlockPos(6, 65, 0), "SNOW 4", 0xFFFF00, "minecraft:snow"),
		new Fixture("gold", new BlockPos(10, 65, -2), "GOLD", 0xFF8000, "minecraft:gold_block")
	};
	private static final List<Waypoint> SEEDED = new ArrayList<>();
	private static Minecraft preparedClient;
	private static boolean prepared;
	private static String mode = "baseline";

	private NativeWorldRenderScenario() {
	}

	public static JsonObject prepare(Minecraft client) {
		JsonObject result = baseResult();
		JsonArray assertions = result.getAsJsonArray("assertions");
		if (client == null || client.level == null || client.player == null) {
			result.addProperty("ready", false);
			return result;
		}
		result.addProperty("ready", true);
		preparedClient = client;
		pinCamera(client);
		validateFixture(client, assertions, result.getAsJsonObject("evidence"));
		append(assertions, NativeSnowParityScenario.validate(client).getAsJsonArray("assertions"));
		check(assertions, "world-native-model-rendering-enabled",
			WaypointsClient.getConfig() != null && WaypointsClient.getConfig().useBlockModel,
			true, WaypointsClient.getConfig() != null && WaypointsClient.getConfig().useBlockModel);

		if (prepared) {
			check(assertions, "world-waypoints-idempotent", SEEDED.size() == FIXTURES.length,
				FIXTURES.length, SEEDED.size());
			return result;
		}
		WaypointManager manager = WaypointsClient.waypointManager;
		boolean idsAvailable = true;
		for (Fixture fixture : FIXTURES) {
			idsAvailable &= manager.getById(waypointId(fixture.id)) == null;
		}
		check(assertions, "world-waypoint-ids-available", idsAvailable, true, idsAvailable);
		if (!idsAvailable) return result;

		for (Fixture fixture : FIXTURES) {
			Waypoint waypoint = manager.createWaypointWithId(waypointId(fixture.id), fixture.pos,
				fixture.label, fixture.color, fixture.iconId, false, Waypoint.Type.NORMAL);
			waypoint.setDisplayMode(Waypoint.DisplayMode.HIDDEN);
			waypoint.setLabelType(Waypoint.LabelType.TEXT);
			waypoint.clearSourcePresetId();
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			waypoint.setShowDistanceOverride(Boolean.TRUE);
			waypoint.setOutlineOpacityPercentOverride(100);
			waypoint.setFillOpacityPercentOverride(35);
			waypoint.setOutlineThicknessOverride(2.5f);
			waypoint.setRenderThroughWallsOverride(Boolean.FALSE);
			SEEDED.add(waypoint);

			BlockState state = client.level.getBlockState(fixture.pos);
			BlockModelShape nativeShape = BlockModelShape.fromVoxelShape(state.getShape(client.level, fixture.pos));
			BlockModelShape captured = waypoint.getBlockModelShape();
			check(assertions, "world-" + fixture.id + "-captured-native-shape",
				captured != null && captured.sameAs(nativeShape), "native outline shape", shapeSummary(captured));
		}
		prepared = true;
		mode = "baseline";
		result.addProperty("seededWaypoints", SEEDED.size());
		return result;
	}

	public static JsonObject setMode(String requestedMode) {
		JsonObject result = baseResult();
		JsonArray assertions = result.getAsJsonArray("assertions");
		boolean known = isKnownMode(requestedMode);
		check(assertions, "world-render-mode-known", known,
			"baseline, visible-depth, normal-depth, through-walls, labels, or opacity-0/50/100", requestedMode);
		check(assertions, "world-render-mode-prepared", prepared, true, prepared);
		if (!known || !prepared) return result;
		pinCamera(preparedClient);

		boolean throughWalls = "through-walls".equals(requestedMode);
		Waypoint.DisplayMode displayMode = "baseline".equals(requestedMode)
			? Waypoint.DisplayMode.HIDDEN
			: ("labels".equals(requestedMode) ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.BLOCK_ONLY);
		int opacity = switch (requestedMode) {
			case "opacity-0" -> 0;
			case "opacity-50" -> 50;
			case "opacity-100" -> 100;
			default -> -1;
		};
		for (Waypoint waypoint : SEEDED) {
			waypoint.setDisplayMode(displayMode);
			waypoint.setRenderThroughWallsOverride(throughWalls);
			waypoint.setOutlineOpacityPercentOverride(opacity >= 0 ? opacity : 100);
			waypoint.setFillOpacityPercentOverride(opacity >= 0 ? opacity : 35);
		}
		mode = requestedMode;
		boolean allUpdated = SEEDED.stream().allMatch(waypoint ->
			waypoint.getDisplayMode() == displayMode
				&& waypoint.hasRenderThroughWallsOverride()
				&& waypoint.getRenderThroughWallsOverride() == throughWalls);
		check(assertions, "world-render-mode-applied", allUpdated, true, allUpdated);
		double yaw = angle(preparedClient.player, "yRot", "getYRot");
		double pitch = angle(preparedClient.player, "xRot", "getXRot");
		check(assertions, "world-render-camera-pinned", nearAngle(yaw, 180.0) && near(pitch, 15.0),
			"yaw 180, pitch 15", "yaw " + yaw + ", pitch " + pitch);
		result.addProperty("mode", mode);
		result.addProperty("seededWaypoints", SEEDED.size());
		return result;
	}

	/** Reapplies the fixture pose immediately before framebuffer capture. */
	public static JsonObject pinCameraForCapture() {
		JsonObject result = baseResult();
		JsonArray assertions = result.getAsJsonArray("assertions");
		check(assertions, "world-capture-camera-available",
			prepared && preparedClient != null && preparedClient.player != null, true,
			prepared && preparedClient != null && preparedClient.player != null);
		if (!prepared || preparedClient == null || preparedClient.player == null) return result;
		pinCamera(preparedClient);
		double yaw = angle(preparedClient.player, "yRot", "getYRot");
		double pitch = angle(preparedClient.player, "xRot", "getXRot");
		boolean mouseReleased = !preparedClient.mouseHandler.isMouseGrabbed();
		boolean pinned = nearAngle(yaw, 180.0) && near(pitch, 15.0);
		check(assertions, "world-capture-camera-pinned", pinned,
			"yaw 180, pitch 15", "yaw " + yaw + ", pitch " + pitch);
		check(assertions, "world-capture-mouse-released", mouseReleased, true, mouseReleased);
		JsonObject evidence = result.getAsJsonObject("evidence");
		evidence.addProperty("yaw", yaw);
		evidence.addProperty("pitch", pitch);
		evidence.addProperty("mouseGrabbed", !mouseReleased);
		return result;
	}

	public static JsonObject cleanup() {
		JsonObject result = baseResult();
		WaypointManager manager = WaypointsClient.waypointManager;
		for (Waypoint waypoint : List.copyOf(SEEDED)) {
			if (manager.getById(waypoint.getId()) == waypoint) manager.removeWaypoint(waypoint);
		}
		WaypointsClient.saveWaypoints();
		WaypointStorage.flushPendingSaves();
		SEEDED.clear();
		preparedClient = null;
		prepared = false;
		mode = "baseline";
		boolean removed = true;
		for (Fixture fixture : FIXTURES) removed &= manager.getById(waypointId(fixture.id)) == null;
		check(result.getAsJsonArray("assertions"), "world-waypoints-cleaned", removed, true, removed);
		return result;
	}

	private static void validateFixture(Minecraft client, JsonArray assertions, JsonObject evidence) {
		BlockState stone = client.level.getBlockState(FIXTURES[0].pos);
		BlockState glass = client.level.getBlockState(FIXTURES[1].pos);
		BlockState slab = client.level.getBlockState(FIXTURES[2].pos);
		BlockState stairs = client.level.getBlockState(FIXTURES[3].pos);
		BlockState snow1 = client.level.getBlockState(FIXTURES[4].pos);
		BlockState snow4 = client.level.getBlockState(FIXTURES[5].pos);
		BlockState gold = client.level.getBlockState(FIXTURES[6].pos);
		checkState(assertions, "stone", stone, stone.is(Blocks.STONE));
		checkState(assertions, "glass", glass, glass.is(Blocks.GLASS));
		checkState(assertions, "bottom-slab", slab,
			slab.is(Blocks.OAK_SLAB) && slab.getValue(SlabBlock.TYPE) == SlabType.BOTTOM);
		checkState(assertions, "north-oak-stairs", stairs, stairs.is(Blocks.OAK_STAIRS)
			&& stairs.getValue(StairBlock.FACING) == Direction.NORTH
			&& stairs.getValue(StairBlock.HALF) == Half.BOTTOM);
		checkState(assertions, "snow-1", snow1,
			snow1.is(Blocks.SNOW) && snow1.getValue(SnowLayerBlock.LAYERS) == 1);
		checkState(assertions, "snow-4", snow4,
			snow4.is(Blocks.SNOW) && snow4.getValue(SnowLayerBlock.LAYERS) == 4);
		checkState(assertions, "occluded-gold", gold, gold.is(Blocks.GOLD_BLOCK));
		for (Fixture fixture : FIXTURES) {
			BlockState platform = client.level.getBlockState(new BlockPos(
				fixture.pos.getX(), 64, fixture.pos.getZ()));
			checkState(assertions, "platform-under-" + fixture.id, platform, platform.is(Blocks.SMOOTH_STONE));
		}
		for (int x = 8; x <= 9; x++) {
			for (int y = 65; y <= 67; y++) {
				BlockPos pos = new BlockPos(x, y, 0);
				BlockState wall = client.level.getBlockState(pos);
				checkState(assertions, "wall-" + x + "-" + y, wall, wall.is(Blocks.STONE));
			}
		}
		for (int index = 0; index < FIXTURES.length - 1; index++) {
			Fixture visible = FIXTURES[index];
			BlockHitResult hit = raycast(client, visible.pos);
			check(assertions, "world-line-of-sight-" + visible.id,
				hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(visible.pos),
				visible.pos.toShortString(), hit.getType() + " " + hit.getBlockPos().toShortString());
		}
		BlockHitResult goldHit = raycast(client, FIXTURES[6].pos);
		BlockPos occluder = goldHit.getBlockPos();
		boolean wallOccludesGold = goldHit.getType() == HitResult.Type.BLOCK
			&& occluder.getX() >= 8 && occluder.getX() <= 9
			&& occluder.getY() >= 65 && occluder.getY() <= 67
			&& occluder.getZ() == 0;
		check(assertions, "world-gold-occluded-by-wall", wallOccludesGold,
			"stone wall x=8..9,y=65..67,z=0", goldHit.getType() + " " + occluder.toShortString());

		checkHeight(client, assertions, "slab", FIXTURES[2].pos, 0.5);
		checkHeight(client, assertions, "snow-1", FIXTURES[4].pos, 0.125);
		checkHeight(client, assertions, "snow-4", FIXTURES[5].pos, 0.5);
		BlockModelShape stairShape = BlockModelHighlightGeometry.captureCurrentShapeData(FIXTURES[3].pos);
		check(assertions, "world-stairs-partial-native-shape", stairShape != null && !isFullCube(stairShape),
			"non-cube native shape", shapeSummary(stairShape));

		double x = client.player.getX();
		double y = client.player.getY();
		double z = client.player.getZ();
		boolean position = near(x, 0.5) && near(y, 65.0) && near(z, 8.5);
		check(assertions, "world-player-position", position, "0.5,65.0,8.5", x + "," + y + "," + z);
		double yaw = angle(client.player, "yRot", "getYRot");
		double pitch = angle(client.player, "xRot", "getXRot");
		boolean rotation = nearAngle(yaw, 180.0) && near(pitch, 15.0);
		check(assertions, "world-player-rotation", rotation, "yaw 180, pitch 15",
			"yaw " + yaw + ", pitch " + pitch);
		evidence.addProperty("playerBlock", client.player.blockPosition().toShortString());
		evidence.addProperty("fixtureWaypoints", FIXTURES.length);
		JsonArray waypointEvidence = new JsonArray();
		for (Fixture fixture : FIXTURES) {
			JsonObject item = new JsonObject();
			item.addProperty("id", waypointId(fixture.id));
			item.addProperty("label", fixture.label);
			item.addProperty("color", String.format("#%06X", fixture.color));
			item.addProperty("x", fixture.pos.getX());
			item.addProperty("y", fixture.pos.getY());
			item.addProperty("z", fixture.pos.getZ());
			waypointEvidence.add(item);
		}
		evidence.add("waypoints", waypointEvidence);
		JsonObject wall = new JsonObject();
		wall.addProperty("min", "8,65,0");
		wall.addProperty("max", "9,67,0");
		wall.addProperty("occludedWaypoint", waypointId("gold"));
		evidence.add("occlusionWall", wall);
	}

	private static void checkHeight(Minecraft client, JsonArray assertions, String id, BlockPos pos,
		double expectedHeight) {
		BlockModelShape shape = BlockModelHighlightGeometry.captureCurrentShapeData(pos);
		double actual = maxY(shape);
		check(assertions, "world-" + id + "-native-height", near(actual, expectedHeight), expectedHeight, actual);
	}

	private static BlockHitResult raycast(Minecraft client, BlockPos target) {
		Vec3 from = client.player.getEyePosition(1.0f);
		BlockModelShape shape = BlockModelHighlightGeometry.captureCurrentShapeData(target);
		BlockModelShape.Box box = largestBox(shape);
		Vec3 to = box != null
			? new Vec3(target.getX() + (box.minX + box.maxX) * 0.5,
				target.getY() + (box.minY + box.maxY) * 0.5,
				target.getZ() + (box.minZ + box.maxZ) * 0.5)
			: new Vec3(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
		return client.level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE,
			ClipContext.Fluid.NONE, client.player));
	}

	private static BlockModelShape.Box largestBox(BlockModelShape shape) {
		BlockModelShape.Box largest = null;
		double volume = -1.0;
		if (shape == null || shape.boxes == null) return null;
		for (BlockModelShape.Box box : shape.boxes) {
			double candidate = (box.maxX - box.minX) * (box.maxY - box.minY) * (box.maxZ - box.minZ);
			if (candidate > volume) {
				largest = box;
				volume = candidate;
			}
		}
		return largest;
	}

	private static void checkState(JsonArray assertions, String id, BlockState state, boolean success) {
		check(assertions, "world-fixture-" + id, success, id, String.valueOf(state));
	}

	private static boolean isFullCube(BlockModelShape shape) {
		if (shape == null || shape.boxes == null || shape.boxes.size() != 1) return false;
		BlockModelShape.Box box = shape.boxes.get(0);
		return near(box.minX, 0) && near(box.minY, 0) && near(box.minZ, 0)
			&& near(box.maxX, 1) && near(box.maxY, 1) && near(box.maxZ, 1);
	}

	private static double maxY(BlockModelShape shape) {
		double max = Double.NaN;
		if (shape != null && shape.boxes != null) {
			for (BlockModelShape.Box box : shape.boxes) max = Double.isNaN(max) ? box.maxY : Math.max(max, box.maxY);
		}
		return max;
	}

	private static String shapeSummary(BlockModelShape shape) {
		return shape == null || shape.boxes == null ? "none"
			: shape.boxes.size() + " boxes, maxY=" + maxY(shape);
	}

	private static JsonObject baseResult() {
		JsonObject result = new JsonObject();
		result.addProperty("ready", prepared);
		result.addProperty("mode", mode);
		result.add("assertions", new JsonArray());
		result.add("evidence", new JsonObject());
		return result;
	}

	private static boolean isKnownMode(String requestedMode) {
		return "baseline".equals(requestedMode)
			|| "visible-depth".equals(requestedMode)
			|| "normal-depth".equals(requestedMode)
			|| "through-walls".equals(requestedMode)
			|| "labels".equals(requestedMode)
			|| "opacity-0".equals(requestedMode)
			|| "opacity-50".equals(requestedMode)
			|| "opacity-100".equals(requestedMode);
	}

	private static void append(JsonArray target, JsonArray source) {
		if (source == null) return;
		for (JsonElement element : source) target.add(element.deepCopy());
	}

	private static void check(JsonArray assertions, String id, boolean success, Object expected, Object actual) {
		JsonObject assertion = new JsonObject();
		assertion.addProperty("id", id);
		assertion.addProperty("success", success);
		assertion.addProperty("expected", String.valueOf(expected));
		assertion.addProperty("actual", String.valueOf(actual));
		assertions.add(assertion);
	}

	private static boolean near(double actual, double expected) {
		return Math.abs(actual - expected) <= 0.001;
	}

	private static boolean nearAngle(double actual, double expected) {
		double delta = Math.floorMod((int)Math.round(actual - expected), 360);
		return delta <= 1 || delta >= 359;
	}

	private static double angle(Object player, String modernName, String legacyName) {
		for (String name : new String[] {modernName, legacyName}) {
			try {
				return ((Number)NativeParityAccess.invoke(player, name, new Class<?>[0])).doubleValue();
			} catch (IllegalStateException unavailable) {
				// Try the accessor name used by the other Minecraft naming generation.
			}
		}
		throw new IllegalStateException("Player rotation accessors are unavailable");
	}

	private static void pinCamera(Minecraft client) {
		if (client == null || client.player == null) {
			throw new IllegalStateException("Cannot pin the native fixture camera without a player");
		}
		// Stop physical desktop movement from changing the view between the pin and framebuffer capture.
		client.mouseHandler.releaseMouse();
		client.player.setYRot(180.0f);
		client.player.setXRot(15.0f);
		// Avoid interpolation from the cursor-release pose on the first world frame.
		for (String field : new String[] {"yRotO", "yRotOld"}) {
			try {
				NativeParityAccess.write(client.player, field, 180.0f);
				break;
			} catch (IllegalStateException absent) {
				// Try the mapping generation's alternate previous-yaw name.
			}
		}
		for (String field : new String[] {"xRotO", "xRotOld"}) {
			try {
				NativeParityAccess.write(client.player, field, 15.0f);
				break;
			} catch (IllegalStateException absent) {
				// Try the mapping generation's alternate previous-pitch name.
			}
		}
	}

	private static String waypointId(String fixtureId) {
		return "native-parity-" + fixtureId;
	}

	private record Fixture(String id, BlockPos pos, String label, int color, String iconId) {
	}
}
