package com.wwaypoints.client;

import com.wwaypoints.WaypointsClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BlockModelWorldLifecycleTest {
	@Test
	void leavingAWorldForgetsLivePositionsButKeepsSavedModels() throws ReflectiveOperationException {
		var field = BlockModelHighlightShapeCache.class.getDeclaredField("LAST_NON_AIR_SHAPES");
		field.setAccessible(true);
		@SuppressWarnings("unchecked")
		var positions = (Map<BlockPos, VoxelShape>) field.get(null);
		var previous = new HashMap<>(positions);
		var list = WaypointsClient.waypointManager.getInternal();
		var marker = new Waypoint("lifecycle", BlockPos.ZERO, "Saved", 0, "", false, Waypoint.Type.NORMAL);
		var slab = Shapes.box(0, 0, 0, 1, 0.5, 1);
		marker.setBlockModelShape(BlockModelShape.fromVoxelShape(slab));
		list.add(marker);
		try {
			positions.put(BlockPos.ZERO, slab);
			BlockModelHighlightGeometry.releaseWorldShapes();
			assertTrue(positions.isEmpty());
			assertNotNull(marker.getBlockModelShape());
			assertEquals(slab.bounds(), marker.getBlockModelShape().toVoxelShape().bounds());
		} finally {
			list.remove(marker);
			positions.clear();
			positions.putAll(previous);
		}
	}
}
