package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSaveQueueTest {
	@TempDir
	Path gameDir;

	@BeforeEach
	void setUp() {
		WaypointStorage.flushPendingSaves();
		ModPaths.setGameDirOverrideForTests(gameDir);
		SaveMigration.resetForTests();
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "async-demo"));
	}

	@AfterEach
	void tearDown() {
		WaypointStorage.flushPendingSaves();
		WaypointStorage.clearActiveLocation();
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void runsQueuedTasksInSubmissionOrder() {
		List<Integer> order = new CopyOnWriteArrayList<>();

		WaypointSaveQueue.enqueueTask(() -> order.add(1));
		WaypointSaveQueue.enqueueTask(() -> order.add(2));
		WaypointStorage.flushPendingSaves();

		assertEquals(List.of(1, 2), order);
	}

	@Test
	void capturesImmutableSnapshotBeforeBackgroundWrite() throws Exception {
		CountDownLatch writerStarted = new CountDownLatch(1);
		CountDownLatch releaseWriter = new CountDownLatch(1);
		WaypointSaveQueue.enqueueTask(() -> {
			writerStarted.countDown();
			try {
				assertTrue(releaseWriter.await(5, TimeUnit.SECONDS));
			} catch (InterruptedException error) {
				Thread.currentThread().interrupt();
				throw new AssertionError(error);
			}
		});
		assertTrue(writerStarted.await(5, TimeUnit.SECONDS));

		List<Waypoint> waypoints = new ArrayList<>();
		waypoints.add(waypoint("first"));
		saveAsync(waypoints);
		waypoints.add(waypoint("second"));

		releaseWriter.countDown();
		WaypointStorage.flushPendingSaves();

		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId("ignored", "minecraft:overworld");
		assertEquals(List.of("first"), loaded.waypoints().stream().map(Waypoint::getId).toList());
	}

	@Test
	void latestQueuedSnapshotWins() {
		saveAsync(List.of(waypoint("first")));
		saveAsync(List.of(waypoint("second")));
		WaypointStorage.flushPendingSaves();

		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId("ignored", "minecraft:overworld");
		assertEquals(List.of("second"), loaded.waypoints().stream().map(Waypoint::getId).toList());
	}

	private static void saveAsync(List<Waypoint> waypoints) {
		WaypointStorage.saveByDimensionIdAsync(
			"ignored",
			"minecraft:overworld",
			waypoints,
			Map.of(),
			Map.of(),
			Map.of(),
			Set.of(),
			Set.of(),
			List.of()
		);
	}

	private static Waypoint waypoint(String id) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
