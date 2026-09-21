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
}
