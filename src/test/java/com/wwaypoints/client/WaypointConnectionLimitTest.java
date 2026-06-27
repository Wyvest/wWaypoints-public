package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointConnectionLimitTest {
	@TempDir
	Path gameDir;

	@BeforeEach
	void setUp() {
		ModPaths.setGameDirOverrideForTests(gameDir);
	}

	@AfterEach
	void tearDown() {
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void countsGeneratedWaypointAreaInclusiveOfBothCorners() {
		assertEquals(33L, WaypointConnectionLimit.connectedWaypointCount(BlockPos.ZERO, new BlockPos(0, 0, 32)));
		assertEquals(32_768L, WaypointConnectionLimit.connectedWaypointCount(BlockPos.ZERO, new BlockPos(31, 31, 31)));
	}

	@Test
	void allowsConnectionsUpToTenThousandGeneratedWaypoints() {
		assertTrue(WaypointConnectionLimit.withinLimit(BlockPos.ZERO, new BlockPos(0, 0, 9_999)));
		assertFalse(WaypointConnectionLimit.withinLimit(BlockPos.ZERO, new BlockPos(0, 0, 10_000)));
		assertFalse(WaypointConnectionLimit.withinLimit(BlockPos.ZERO, new BlockPos(31, 31, 31)));
	}

	@Test
	void managerUsesAreaLimitWhenConnectingWaypoints() {
		WaypointManager manager = new WaypointManager();
		Waypoint first = waypoint("first", 0, 0, 0);
		Waypoint second = waypoint("second", 0, 0, 33);
		manager.replaceAll(List.of(first, second), Map.of(), Map.of(), Map.of());

		Waypoint clump = manager.connectWaypoints(first, second);

		assertNotNull(clump);
		assertEquals(Waypoint.Type.CLUMP, clump.getType());
		assertEquals(34, manager.getClumpData(clump.getId()).size());
	}

	@Test
	void managerRejectsConnectionsAboveAreaLimit() {
		WaypointManager manager = new WaypointManager();
		Waypoint first = waypoint("first", 0, 0, 0);
		Waypoint second = waypoint("second", 31, 31, 31);
		manager.replaceAll(List.of(first, second), Map.of(), Map.of(), Map.of());

		assertNull(manager.connectWaypoints(first, second));
	}

	private static Waypoint waypoint(String id, int x, int y, int z) {
		return new Waypoint(id, new BlockPos(x, y, z), id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
