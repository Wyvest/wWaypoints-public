package com.wwaypoints.client;

import com.wwaypoints.client.screen.UiToast;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSaveQueueTest {
	private static final String OVERWORLD = "minecraft:overworld";
	@TempDir
	Path gameDir;

	@BeforeEach
	void setUp() {
		WaypointStorage.flushPendingSaves();
		WaypointSaveQueue.forgetFailedSaves();
		UiToast.clear("waypoint-save");
		ModPaths.setGameDirOverrideForTests(gameDir);
		SaveMigration.resetForTests();
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "async-demo"));
	}

	@AfterEach
	void tearDown() {
		WaypointStorage.flushPendingSaves();
		WaypointSaveQueue.forgetFailedSaves();
		UiToast.clear("waypoint-save");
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

	@Test
	void aFailedSaveIsRetriedWhenTheWorldIsLeft() throws Exception {
		Path file = block(OVERWORLD);
		saveAsync(List.of(waypoint("home")));
		WaypointStorage.flushPendingSaves();
		assertTrue(notSavedNotice());

		unblock(file);
		assertTrue(WaypointStorage.finishPendingSaves());

		assertEquals(List.of("home"), savedIds(OVERWORLD));
	}

	@Test
	void theRetryHappensOnceAndIsNotKeptForAnotherWorld() throws Exception {
		Path file = block(OVERWORLD);
		saveAsync(List.of(waypoint("home")));

		assertFalse(WaypointStorage.finishPendingSaves());
		assertTrue(notSavedNotice());

		unblock(file);
		assertTrue(WaypointStorage.finishPendingSaves());
		assertFalse(Files.exists(file));
	}

	@Test
	void aNewerSaveOfTheSameDimensionReplacesTheFailedOne() throws Exception {
		Path file = block(OVERWORLD);
		saveAsync(List.of(waypoint("old")));
		WaypointStorage.flushPendingSaves();
		unblock(file);
		saveAsync(List.of(waypoint("new")));

		assertTrue(WaypointStorage.finishPendingSaves());

		assertEquals(List.of("new"), savedIds(OVERWORLD));
	}

	@Test
	void anImportWrittenAfterTheFailureIsKept() throws Exception {
		Path file = block(OVERWORLD);
		saveAsync(List.of(waypoint("old")));
		WaypointStorage.flushPendingSaves();
		unblock(file);
		var imported = new WaypointStorage.LoadResult(List.of(waypoint("imported")), Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), List.of());
		assertTrue(WaypointStorage.trySaveDimension("ignored", WaypointStorage.DimensionKey.OVERWORLD, imported));

		assertTrue(WaypointStorage.finishPendingSaves());

		assertEquals(List.of("imported"), savedIds(OVERWORLD));
	}

	@Test
	void aFileReplacedOutsideTheQueueIsKept() throws Exception {
		Path file = WaypointStorage.getPathForDimensionId("ignored", OVERWORLD);
		Files.createDirectories(file.getParent());
		// The writer refuses to replace a damaged save that has no readable backup.
		Files.writeString(file, "damaged");
		saveAsync(List.of(waypoint("old")));
		WaypointStorage.flushPendingSaves();
		String repaired = "{\"waypoints\":[{\"id\":\"repaired\",\"x\":1,\"y\":2,\"z\":3}]}";
		Files.writeString(file, repaired);

		UiToast.clear("waypoint-save");
		assertFalse(WaypointStorage.finishPendingSaves(), "the waypoints from the failed save are not on the disk");
		assertTrue(notSavedNotice());

		assertEquals(repaired, Files.readString(file));
	}

	@Test
	void oneFailedDimensionDoesNotStopTheOthers() throws Exception {
		Path blocked = block("minecraft:the_nether");
		saveAsync("minecraft:the_nether", List.of(waypoint("fortress")));
		saveAsync(List.of(waypoint("home")));

		assertFalse(WaypointStorage.finishPendingSaves());

		assertEquals(List.of("home"), savedIds(OVERWORLD));
		assertTrue(Files.isDirectory(blocked));
	}

	@Test
	void aFactoryResetForgetsFailedSaves() throws Exception {
		Path file = block(OVERWORLD);
		saveAsync(List.of(waypoint("home")));
		WaypointStorage.flushPendingSaves();

		assertTrue(FactoryResetService.deleteAllPersistentData().success());

		assertTrue(WaypointStorage.finishPendingSaves());
		assertFalse(Files.exists(file));
	}

	@Test
	void successfulSavesLeaveNothingToRetryOrReport() {
		saveAsync(List.of(waypoint("first")));
		saveAsync(List.of(waypoint("second")));

		assertTrue(WaypointStorage.finishPendingSaves());

		assertEquals(List.of("second"), savedIds(OVERWORLD));
		assertFalse(notSavedNotice());
	}

	/** A folder with a file in it cannot be replaced by a save on any system. */
	private static Path block(String dimension) throws Exception {
		Path file = WaypointStorage.getPathForDimensionId("ignored", dimension);
		Files.createDirectories(file);
		Files.writeString(file.resolve("in-the-way"), "");
		return file;
	}

	private static void unblock(Path file) throws Exception {
		Files.delete(file.resolve("in-the-way"));
		Files.delete(file);
	}

	private static boolean notSavedNotice() {
		return UiToast.visible(System.currentTimeMillis()).stream().anyMatch(toast -> toast.title().equals("Waypoints not saved"));
	}

	private static List<String> savedIds(String dimension) {
		return WaypointStorage.loadByDimensionId("ignored", dimension).waypoints().stream().map(Waypoint::getId).toList();
	}

	private static void saveAsync(List<Waypoint> waypoints) {
		saveAsync(OVERWORLD, waypoints);
	}

	private static void saveAsync(String dimension, List<Waypoint> waypoints) {
		WaypointStorage.saveByDimensionIdAsync(
			"ignored",
			dimension,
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
