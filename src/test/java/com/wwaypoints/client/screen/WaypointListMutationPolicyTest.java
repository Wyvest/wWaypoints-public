package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListMutationPolicyTest {
	@Test
	void checksEverySelectedSourceInsteadOfOnlyDragOrigin() {
		Waypoint editable = waypoint("editable");
		Waypoint readOnly = waypoint("read-only");

		var decision = WaypointListMutationPolicy.firstDenied(
			List.of(editable, readOnly),
			waypoint -> waypoint == readOnly ? "read only" : null,
			null,
			ignored -> null
		);

		assertFalse(decision.allowed());
		assertEquals("read only", decision.reason());
	}

	@Test
	void checksDestinationAfterAllSources() {
		Waypoint source = waypoint("source");
		Waypoint destination = waypoint("destination");

		var denied = WaypointListMutationPolicy.firstDenied(
			List.of(source), ignored -> null, destination, ignored -> "destination is read only");
		var allowed = WaypointListMutationPolicy.firstDenied(
			List.of(source), ignored -> null, destination, ignored -> null);

		assertFalse(denied.allowed());
		assertEquals("destination is read only", denied.reason());
		assertTrue(allowed.allowed());
	}

	@Test
	void folderVisibilityIsLocalOnly() {
		Waypoint folder = new Waypoint("folder", BlockPos.ZERO, "folder", 0xFFFFFF,
			"minecraft:stone", false, Waypoint.Type.FOLDER);

		assertTrue(WaypointListMutationPolicy.canMutateVisibility(null, List.of(folder)).allowed());
	}

	private static Waypoint waypoint(String id) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
