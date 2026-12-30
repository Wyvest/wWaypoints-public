package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WaypointWorldLocationMigrationTest {
	@TempDir Path directory;
	private WaypointStorage.WorldLocation previousLocation;

	@BeforeEach void useTemporaryGameDirectory() {
		previousLocation = WaypointStorage.getActiveLocation();
		ModPaths.setGameDirOverrideForTests(directory);
	}

	@AfterEach void restoreGameDirectory() {
		WaypointStorage.setActiveLocation(previousLocation);
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void copiesAddressBasedDimensionAndBackupWithoutRemovingSource() throws Exception {
		var old = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "address.realms.invalid");
		var realm = new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "Shared_Home_Alex");
		Path source = ModPaths.worldDir(old.kind(), old.safeName());
		Path target = ModPaths.worldDir(realm.kind(), realm.safeName());
		Files.createDirectories(source.resolve("backups"));
		Waypoint waypoint = new WaypointManager().createWaypointWithId("saved-id", BlockPos.ZERO,
			"Saved in Realm", 123, "stone", false, Waypoint.Type.NORMAL);
		String saved = WaypointStorageSerializer.buildLegacyRoot(List.of(waypoint), Map.of(), Map.of(), Map.of()).toString();
		Files.writeString(source.resolve("minecraft_overworld.json"), saved);
		Files.writeString(source.resolve("backups/minecraft_overworld.1.json"), "backup waypoints");

		WaypointWorldLocationMigration.copyIfTargetEmpty(old, realm);

		assertEquals(saved, Files.readString(target.resolve("minecraft_overworld.json")));
		assertEquals("backup waypoints", Files.readString(target.resolve("backups/minecraft_overworld.1.json")));
		assertEquals(saved, Files.readString(source.resolve("minecraft_overworld.json")));
		WaypointStorage.setActiveLocation(realm);
		var loaded = WaypointStorage.loadByDimensionId("realm_Shared_Home_Alex", "minecraft:overworld");
		assertEquals(List.of("saved-id"), loaded.waypoints().stream().map(Waypoint::getId).toList());
	}

	@Test void keepsAnExistingRealmSaveInsteadOfOverwritingIt() throws Exception {
		var old = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "address.realms.invalid");
		var realm = new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "Shared_Home_Alex");
		Path source = ModPaths.worldDir(old.kind(), old.safeName()).resolve("minecraft_overworld.json");
		Path target = ModPaths.worldDir(realm.kind(), realm.safeName()).resolve("minecraft_overworld.json");
		Files.createDirectories(source.getParent());
		Files.createDirectories(target.getParent());
		Files.writeString(source, "old waypoints");
		Files.writeString(target, "current waypoints");

		WaypointWorldLocationMigration.copyIfTargetEmpty(old, realm);

		assertEquals("current waypoints", Files.readString(target));
	}

	@Test void copiesBackupOnlyAddressSaveForNormalRecovery() throws Exception {
		var old = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "address.realms.invalid");
		var realm = new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "Shared_Home_Alex");
		Path source = ModPaths.worldDir(old.kind(), old.safeName()).resolve("minecraft_overworld.json.bak");
		Path target = ModPaths.worldDir(realm.kind(), realm.safeName()).resolve("minecraft_overworld.json.bak");
		Files.createDirectories(source.getParent());
		Files.writeString(source, "recoverable waypoints");

		WaypointWorldLocationMigration.copyIfTargetEmpty(old, realm);

		assertEquals("recoverable waypoints", Files.readString(target));
	}

	@Test void anIncompleteCopyIsNotPublishedAndTheNextJoinTriesAgain() throws Exception {
		var old = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "address.realms.invalid");
		var realm = new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "Shared_Home_Alex");
		Path source = ModPaths.worldDir(old.kind(), old.safeName());
		Path target = ModPaths.worldDir(realm.kind(), realm.safeName());
		Files.createDirectories(source.resolve("backups"));
		Files.writeString(source.resolve("minecraft_overworld.json"), "overworld");
		Files.writeString(source.resolve("minecraft_the_nether.json"), "nether");
		Files.writeString(source.resolve("backups/minecraft_overworld.1.json"), "backup");
		// A file where the backups folder has to go makes part of the copy fail on every system.
		Files.createDirectories(target);
		Path obstacle = Files.writeString(target.resolve("backups"), "in the way");

		assertEquals(old, WaypointWorldLocationMigration.migrate(old, realm));

		assertEquals(List.of("backups"), names(target));
		assertEquals("in the way", Files.readString(obstacle));
		assertEquals("nether", Files.readString(source.resolve("minecraft_the_nether.json")));
		assertEquals(List.of("Shared_Home_Alex"), names(target.getParent()));

		Files.delete(obstacle);
		assertEquals(realm, WaypointWorldLocationMigration.migrate(old, realm));

		assertEquals("overworld", Files.readString(target.resolve("minecraft_overworld.json")));
		assertEquals("nether", Files.readString(target.resolve("minecraft_the_nether.json")));
		assertEquals("backup", Files.readString(target.resolve("backups/minecraft_overworld.1.json")));
		assertEquals(List.of("Shared_Home_Alex"), names(target.getParent()));
	}

	@Test void aRecoveryCopyAlreadyInTheRealmFolderIsKept() throws Exception {
		var old = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "address.realms.invalid");
		var realm = new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "Shared_Home_Alex");
		Path source = ModPaths.worldDir(old.kind(), old.safeName());
		Path target = ModPaths.worldDir(realm.kind(), realm.safeName());
		Files.createDirectories(source);
		Files.createDirectories(target);
		Files.writeString(source.resolve("minecraft_overworld.json"), "overworld");
		Files.writeString(source.resolve("minecraft_overworld.json.pre-v11.bak"), "old recovery copy");
		Files.writeString(target.resolve("minecraft_overworld.json.pre-v11.bak"), "realm recovery copy");

		assertEquals(realm, WaypointWorldLocationMigration.migrate(old, realm));

		assertEquals("overworld", Files.readString(target.resolve("minecraft_overworld.json")));
		assertEquals("realm recovery copy", Files.readString(target.resolve("minecraft_overworld.json.pre-v11.bak")));
	}

	@Test void aRealmWithoutAnOldSaveUsesItsOwnFolder() {
		var old = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "address.realms.invalid");
		var realm = new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "Shared_Home_Alex");
		assertEquals(realm, WaypointWorldLocationMigration.migrate(old, realm));
		assertEquals(realm, WaypointWorldLocationMigration.migrate(null, realm));
		assertFalse(Files.exists(ModPaths.worldsRootDir()));
	}

	private static List<String> names(Path directory) throws Exception {
		try (var files = Files.list(directory)) {
			return files.map(path -> path.getFileName().toString()).sorted().toList();
		}
	}
}
