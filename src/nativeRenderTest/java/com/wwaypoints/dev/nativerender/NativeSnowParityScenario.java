package com.wwaypoints.dev.nativerender;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Native-runtime coverage for snow support rules that cannot run under Forge 47 JUnit. */
public final class NativeSnowParityScenario {
	private NativeSnowParityScenario() {
	}

	public static JsonObject validate(Minecraft client) {
		return validate(client != null && client.level != null && client.player != null ? client.level : null);
	}

	/** Runs the same native block-state assertions after loader initialization, without a world. */
	public static JsonObject validateInitializedBlocks() {
		return validate(EmptyBlockGetter.INSTANCE);
	}

	private static JsonObject validate(BlockGetter level) {
		JsonObject result = new JsonObject();
		JsonArray assertions = new JsonArray();
		result.add("assertions", assertions);
		if (level == null) {
			result.addProperty("ready", false);
			return result;
		}

		result.addProperty("ready", true);
		JsonObject evidence = new JsonObject();
		for (int layers = 1; layers <= 8; layers++) {
			var state = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
			boolean floorControl = (boolean)NativeParityAccess.invoke(standingSupport(), "isFloorControl",
				new Class<?>[] {BlockState.class}, state);
			check(assertions, "snow-" + layers + "-floor-control", floorControl == (layers == 1),
				layers == 1, floorControl);

			var shape = floorControl
				? state.getShape(level, BlockPos.ZERO)
				: state.getCollisionShape(level, BlockPos.ZERO);
			double standingY = (layers - 1) / 8.0;
			boolean supported = shape.toAabbs().stream().anyMatch(box -> (boolean)NativeParityAccess.invoke(
				standingSupport(), "touchesFeet",
				new Class<?>[] {AABB.class, double.class, BlockPos.class, AABB.class, boolean.class},
				feet(standingY), standingY, BlockPos.ZERO, box, floorControl));
			check(assertions, "snow-" + layers + "-standing-support", supported, true, supported);
			evidence.addProperty("snow" + layers + "ShapeBoxes", shape.toAabbs().size());
		}
		result.add("evidence", evidence);
		return result;
	}

	private static Class<?> standingSupport() {
		try {
			return Class.forName("com.wwaypoints.client.StandingWaypointSupport", false,
				WaypointsClient.class.getClassLoader());
		} catch (ClassNotFoundException failure) {
			throw new IllegalStateException("Standing waypoint support is unavailable", failure);
		}
	}

	private static AABB feet(double y) {
		return new AABB(0.2, y, 0.2, 0.8, y + 1.8, 0.8);
	}

	private static void check(JsonArray assertions, String id, boolean success, Object expected, Object actual) {
		JsonObject assertion = new JsonObject();
		assertion.addProperty("id", id);
		assertion.addProperty("success", success);
		assertion.addProperty("expected", String.valueOf(expected));
		assertion.addProperty("actual", String.valueOf(actual));
		assertions.add(assertion);
	}
}
