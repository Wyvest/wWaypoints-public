package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFileEdit;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.importers.xaero.XaeroWaypointImporter.DuplicateMode;
import com.wwaypoints.importers.xaero.XaeroWaypointImporter.ImportOptions;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.AbstractList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class XaeroImportTargetTest {
	private static final WaypointStorage.DimensionKey DIM = WaypointStorage.DimensionKey.NETHER;
	private static final List<WaypointMenuNavigation.Entry> ROUTE = List.of(
		new WaypointMenuNavigation.Entry(WaypointMenuNavigation.ScopeType.FOLDER, "f"));
	private final WaypointStorage.WorldLocation previous = WaypointStorage.getActiveLocation();
	@TempDir Path directory;
	private XaeroImportTarget target;
	private Path destination;

	@BeforeEach
	void setUp() throws Exception {
		ModPaths.setGameDirOverrideForTests(directory);
		WaypointStorage.setLegacyColorLabelsOverrideForTests(false);
		WaypointStorage.setActiveLocation(location("First"));
		target = XaeroImportTarget.capture();
		destination = WaypointStorage.getPath(target.worldId(), DIM);
		Files.createDirectories(destination.getParent());
	}

	@AfterEach
	void restore() {
		WaypointStorage.setActiveLocation(previous);
		WaypointStorage.setLegacyColorLabelsOverrideForTests(null);
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void aWorldChangeCannotRedirectOrPublishAPendingWrite() throws Exception {
		saveHome();
		byte[] original = Files.readAllBytes(destination);
		var loaded = target.load(DIM);
		WaypointStorage.setActiveLocation(location("Second"));
		assertThrows(IllegalStateException.class, () -> target.load(DIM));
		assertThrows(IllegalStateException.class, () -> target.save(DIM, new WaypointManager(), loaded));
		assertFalse(WaypointStorage.trySaveDimension(target.worldId(), DIM, loaded.data(), target.storageLocation()));
		assertFalse(Files.exists(WaypointStorage.getPath(target.worldId(), DIM)));
		assertArrayEquals(original, Files.readAllBytes(destination));
	}

	@Test
	void destinationChangeWhileSerializingDoesNotOverwriteEitherWorld() throws Exception {
		saveHome();
		byte[] original = Files.readAllBytes(destination);
		var loaded = target.load(DIM);
		WaypointManager manager = new WaypointManager() {
			@Override public List<Waypoint> getInternal() {
				// Switch on the first item read, after the initial destination check and save queue drain.
				return new AbstractList<>() {
					@Override public int size() { return loaded.data().waypoints().size(); }
					@Override public Waypoint get(int index) {
						WaypointStorage.setActiveLocation(location("Second"));
						return loaded.data().waypoints().get(index);
					}
				};
			}
		};
		loaded.data().waypoints().get(0).setName("Old import");
		assertThrows(XaeroImportTarget.Failure.class, () -> target.save(DIM, manager, loaded));
		assertArrayEquals(original, Files.readAllBytes(destination));
		assertFalse(Files.exists(WaypointStorage.getPath(target.worldId(), DIM)));
	}

	@Test
	void corruptOrUnwritableDimensionsDoNotReportSuccess() throws Exception {
		Files.writeString(destination, "{broken");
		assertThrows(IllegalStateException.class, () -> target.load(DIM));
		assertEquals("{broken", Files.readString(destination));
		Files.delete(destination);
		var loaded = target.load(DIM);
		Files.createDirectory(destination.resolveSibling(destination.getFileName() + ".tmp"));
		assertThrows(IllegalStateException.class, () -> target.save(DIM, new WaypointManager(), loaded));
		assertFalse(Files.exists(destination));
	}

	@Test
	void duplicateOnlyImportDoesNotRewriteOrResetNavigation() throws Exception {
		saveHome();
		FileTime timestamp = FileTime.fromMillis(1_500_000_000_000L);
		Files.setLastModifiedTime(destination, timestamp);
		var row = new XaeroWaypointParser.Parsed("Duplicate", 1, 65, 2, 123, false);
		var result = XaeroWaypointImporter.importDimension(List.of(row), options(DuplicateMode.SKIP), target, DIM);
		assertEquals(0, result.imported());
		assertEquals(1, result.skippedDuplicates());
		assertEquals(timestamp, Files.getLastModifiedTime(destination));
		assertEquals(ROUTE, target.load(DIM).data().waypointMenuNavStack());
	}

	@Test
	void overwritesExistingAndNewDuplicatesWithoutCopyingDeathMarkers() {
		saveHome();
		var rows = List.of(
			new XaeroWaypointParser.Parsed("House", 1, 65, 2, 111, false),
			new XaeroWaypointParser.Parsed("North", 10, 67, -17, 222, false),
			new XaeroWaypointParser.Parsed("Base", 10, 67, -17, 333, true),
			new XaeroWaypointParser.Parsed("gui.xaero_deathwaypoint", 20, 70, 0, 444, false));
		var result = XaeroWaypointImporter.importDimension(rows, options(DuplicateMode.OVERWRITE_EXISTING), target, DIM);
		assertEquals(1, result.imported());
		assertEquals(2, result.overwritten());
		var saved = target.load(DIM).data();
		assertEquals(ROUTE, saved.waypointMenuNavStack());
		assertEquals(3, saved.waypoints().size());
		assertTrue(saved.waypoints().stream().anyMatch(w -> w.getId().equals("w") && w.getName().equals("House")));
		assertTrue(saved.waypoints().stream().anyMatch(w -> w.getName().equals("Base") && w.isHidden()
			&& w.getPosition().equals(new BlockPos(10, 66, -17))));
	}

	@Test
	void importedFolderFollowsSourceOrderAndSkipsEarlierDuplicates() {
		var rows = List.of(
			new XaeroWaypointParser.Parsed("Far", 200, 65, 20, 123, false),
			new XaeroWaypointParser.Parsed("Near", 10, 65, 20, 123, false),
			new XaeroWaypointParser.Parsed("Ignored", 200, 65, 20, 456, true));
		var options = new ImportOptions(DuplicateMode.SKIP, true, "Imported", false, null, null, null, null, null, null);
		var result = XaeroWaypointImporter.importDimension(rows, options.normalized(), target, DIM);
		assertEquals(2, result.imported());
		assertEquals(1, result.skippedDuplicates());
		var saved = target.load(DIM).data();
		assertEquals(1, saved.foldersById().size());
		var ids = saved.foldersById().values().iterator().next().getMemberIds();
		var names = ids.stream().map(id -> saved.waypoints().stream()
			.filter(w -> w.getId().equals(id)).findFirst().orElseThrow().getName()).toList();
		assertEquals(List.of("Far", "Near"), names);
	}

	@Test
	void committedChangesKeepFoldsAndRoute() {
		saveHome();
		var loaded = target.load(DIM);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(loaded.data().waypoints(), loaded.data().clumpsById(), loaded.data().groupsById(), loaded.data().foldersById());
		manager.getById("w").setName("Imported");
		target.save(DIM, manager, loaded);
		var saved = target.load(DIM).data();
		assertEquals(ROUTE, saved.waypointMenuNavStack());
		assertEquals(Set.of("f"), saved.foldedFolderIds());
		assertTrue(saved.waypoints().stream().anyMatch(p -> p.getName().equals("Imported")));
	}

	@Test
	void concurrentCopyIntoTheSameDimensionWinsOverAnOlderImport() throws Exception {
		saveHome();
		var loaded = target.load(DIM);
		var stale = new WaypointManager();
		stale.replaceAll(loaded.data().waypoints(), loaded.data().clumpsById(), loaded.data().groupsById(), loaded.data().foldersById());
		stale.getById("w").setName("Stale import");

		var newer = WaypointStorage.loadForUpdate(target.worldId(), DIM);
		newer.waypoints().stream().filter(w -> w.getId().equals("w")).findFirst().orElseThrow().setName("Newer copy");
		assertTrue(WaypointStorage.trySaveDimension(target.worldId(), DIM, newer));
		byte[] expected = Files.readAllBytes(destination);
		assertThrows(XaeroImportTarget.Failure.class, () -> target.save(DIM, stale, loaded));
		assertArrayEquals(expected, Files.readAllBytes(destination));
	}

	@Test
	void anEditWithTheSameLengthAndTimestampStillWins() throws Exception {
		saveHome();
		var loaded = target.load(DIM);
		var timestamp = Files.getLastModifiedTime(destination);
		long length = Files.size(destination);
		String contents = Files.readString(destination);
		assertTrue(contents.contains("Home"));
		String newer = contents.replace("Home", "Base");
		Files.writeString(destination, newer);
		Files.setLastModifiedTime(destination, timestamp);
		assertEquals(length, Files.size(destination));
		assertThrows(XaeroImportTarget.Failure.class, () -> target.save(DIM, new WaypointManager(), loaded));
		assertEquals(newer, Files.readString(destination));
	}

	@Test
	void anotherDimensionDoesNotCancelAnImport() {
		saveHome();
		var loaded = target.load(DIM);
		var other = WaypointStorage.DimensionKey.END;
		assertTrue(WaypointStorage.trySaveDimension(target.worldId(), other, loaded.data()));
		var manager = new WaypointManager();
		manager.replaceAll(loaded.data().waypoints(), loaded.data().clumpsById(), loaded.data().groupsById(), loaded.data().foldersById());
		manager.getById("w").setName("Base");
		target.save(DIM, manager, loaded);
		assertTrue(target.load(DIM).data().waypoints().stream().anyMatch(point -> point.getName().equals("Base")));
		assertTrue(target.load(other).data().waypoints().stream().anyMatch(point -> point.getName().equals("Home")));
	}

	@Test
	void aLiveEditCancelsTheImportBeforeItsDelayedSaveIsQueued() throws Exception {
		saveHome();
		var loaded = target.load(DIM);
		byte[] original = Files.readAllBytes(destination);
		WaypointFileEdit.notePendingEdit();
		assertEquals(target.saveSequence(), XaeroImportTarget.capture().saveSequence());
		assertThrows(XaeroImportTarget.Failure.class, () -> target.save(DIM, new WaypointManager(), loaded));
		assertArrayEquals(original, Files.readAllBytes(destination));
		assertNotNull(XaeroImportTarget.capture().load(DIM));
	}

	private void saveHome() {
		var folder = new Waypoint("f", BlockPos.ZERO, "Folder", 123, "minecraft:stone", false, Waypoint.Type.FOLDER);
		var home = new Waypoint("w", new BlockPos(1, 64, 2), "Home", 123, "minecraft:stone", false, Waypoint.Type.NORMAL);
		var contents = new FolderData("f");
		contents.addMember("w");
		WaypointStorage.save(target.worldId(), DIM, List.of(folder, home), Map.of(), Map.of(), Map.of("f", contents),
			Set.of(), Set.of("f"), ROUTE);
	}

	private static ImportOptions options(DuplicateMode mode) {
		return new ImportOptions(mode, false, "Imported", false, null, null, null, null, null, null).normalized();
	}

	private static WaypointStorage.WorldLocation location(String name) {
		return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, name);
	}

	@Test
	void replacingFollowsTheSourceVisibilityBothWays() {
		saveHome();
		for (boolean disabled : new boolean[]{true, false}) {
			var row = new XaeroWaypointParser.Parsed("Home", 1, 65, 2, 111, disabled);
			XaeroWaypointImporter.importDimension(List.of(row), options(DuplicateMode.OVERWRITE_EXISTING), target, DIM);
			assertEquals(disabled, target.load(DIM).data().waypoints().stream()
				.filter(w -> w.getId().equals("w")).findFirst().orElseThrow().isHidden());
		}
	}

	@Test
	void aFolderNamedHopliteNeverMeansTheAutomaticOne() {
		var automatic = new Waypoint("auto", BlockPos.ZERO, "Hoplite", 0xFF8A00, "wwaypoints:autopick", false, Waypoint.Type.FOLDER);
		WaypointStorage.save(target.worldId(), DIM, List.of(automatic), Map.of(), Map.of(), Map.of("auto", new FolderData("auto")),
			Set.of(), Set.of(), List.of());
		var options = new ImportOptions(DuplicateMode.SKIP, true, "Hoplite", false, null, null, null, null, null, null).normalized();
		for (int x : new int[]{10, 20}) {
			XaeroWaypointImporter.importDimension(List.of(new XaeroWaypointParser.Parsed("Home", x, 65, 2, 1, false)), options, target, DIM);
		}
		var saved = target.load(DIM).data();
		assertEquals(2, saved.waypoints().stream().filter(w -> w.getType() == Waypoint.Type.FOLDER).count());
		assertTrue(saved.foldersById().get("auto").getMemberIds().isEmpty());
		assertEquals(2, saved.foldersById().entrySet().stream().filter(e -> !e.getKey().equals("auto"))
			.findFirst().orElseThrow().getValue().getMemberIds().size());
	}
}
