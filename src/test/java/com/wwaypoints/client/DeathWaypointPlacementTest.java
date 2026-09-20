package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dying where a waypoint already stands used to drop the death silently. Deaths happen most often
 * around bases and farms, which is exactly where waypoints are densest, so the marker has to land
 * somewhere rather than nowhere.
 */
class DeathWaypointPlacementTest {
	@Test
	void freeBlockIsUsedAsIs() {
		WaypointManager manager = manager();
		assertEquals(new BlockPos(4, 5, 6), DeathWaypointRuntime.nearestFreeCell(manager, new BlockPos(4, 5, 6)));
	}

	@Test
	void occupiedBlockFallsBackToAnAdjacentCell() {
		BlockPos death = new BlockPos(10, 64, 10);
		WaypointManager manager = manager(waypointAt("existing", death));

		BlockPos resolved = DeathWaypointRuntime.nearestFreeCell(manager, death);

		assertNotNull(resolved, "an adjacent block must be offered instead of dropping the death");
		assertTrue(manager.getWaypointAt(resolved) == null && !manager.isOccupied(resolved));
		assertTrue(resolved.distSqr(death) <= 3.0, "the fallback stays adjacent to the real death position");
	}

	@Test
	void fallbackPrefersTheClosestFreeCell() {
		BlockPos death = new BlockPos(0, 64, 0);
		// Fill the whole first shell except one face neighbour, which must win on distance.
		BlockPos expected = new BlockPos(1, 64, 0);
		java.util.List<Waypoint> blockers = new java.util.ArrayList<>();
		int index = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos candidate = death.offset(dx, dy, dz);
					if (candidate.equals(expected)) continue;
					blockers.add(waypointAt("blocker" + index++, candidate));
				}
			}
		}
		WaypointManager manager = manager(blockers.toArray(new Waypoint[0]));

		assertEquals(expected, DeathWaypointRuntime.nearestFreeCell(manager, death));
	}

	private static WaypointManager manager(Waypoint... waypoints) {
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(waypoints), Map.of(), Map.of(), Map.of());
		return manager;
	}

	private static Waypoint waypointAt(String id, BlockPos position) {
		return new Waypoint(id, position, id, 0xFFFFFF, "", false, Waypoint.Type.NORMAL);
	}
}
