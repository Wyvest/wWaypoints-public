//? if >=26.2 {
/*package com.wwaypoints.client;

import com.google.gson.JsonParser;
import com.mojang.realmsclient.dto.RealmsServer;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RealmWorldContextTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String WORLD_ID = "realm_Survival";
	@TempDir Path directory;
	private final WaypointStorage.WorldLocation previousLocation = WaypointStorage.getActiveLocation();

	@BeforeAll static void detectGameVersion() {
		SharedConstants.tryDetectVersion();
	}

	@BeforeEach void useTemporaryGameDirectory() {
		WaypointStorage.flushPendingSaves();
		RealmConnectionContext.resetForTests();
		ModPaths.setGameDirOverrideForTests(directory);
		SaveMigration.resetForTests();
	}

	@AfterEach void clearContext() {
		WaypointStorage.flushPendingSaves();
		RealmConnectionContext.resetForTests();
		WaypointStorage.setActiveLocation(previousLocation);
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void aRealmKeepsItsNameFolderWhenItsAddressChanges() {
		RealmsServer realm = realm(42, "Shared Home");
		RealmConnectionContext.rememberRealms(List.of(realm, realm(7, "Another")));
		ServerData first = server("Shared Home", "one.realms.invalid");
		ServerData second = server("Shared Home", "two.realms.invalid");
		assertTrue(WorldContextResolver.isRealmServer(first));
		assertEquals("realm_Shared_Home", WorldContextResolver.realmWorldId(first));

		assertEquals("Shared_Home", join(realm, first));
		save("home");
		assertEquals("Shared_Home", join(realm, second));
		assertEquals(List.of("home"), ids());
	}

	@Test void aRealmWithoutAKnownIdKeepsItsNameFolder() {
		RealmConnectionContext.rememberRealms(List.of(realm(1, "Survival"), realm(2, "Survival")));
		ServerData server = server("Survival", "one.realms.invalid");
		WorldContextResolver.separateRealm(server);
		assertEquals("Survival", WorldContextResolver.realmWorldLocation(server).safeName());
	}

	@Test void twoRealmsWithTheSameNameKeepEverythingAndThenSeparate() {
		RealmsServer first = realm(1, "Survival");
		RealmsServer second = realm(2, "Survival");
		RealmConnectionContext.rememberRealms(List.of(first));
		assertEquals("Survival", join(first, server("Survival", "one.realms.invalid")));
		save("base", "farm");
		RealmConnectionContext.rememberRealms(List.of(first, second));

		assertNotEquals("Survival", join(second, server("Survival", "two.realms.invalid")));
		assertEquals(List.of("base", "farm"), ids(), "a Realm must never open empty because of the separation");
		save("farm");

		assertEquals("Survival", join(first, server("Survival", "three.realms.invalid")));
		assertEquals(List.of("base", "farm"), ids());
		save("base");
		join(second, server("Survival", "four.realms.invalid"));
		assertEquals(List.of("farm"), ids());
		assertEquals(WORLD_ID, WorldContextResolver.realmWorldId(server("Survival", "four.realms.invalid")),
			"sharing still finds the same Realm for everyone");
	}

	@Test void aConnectionDoesNotUseTheIdOfAnotherRealm() {
		RealmConnectionContext.rememberConnection(realm(1, "Survival"), server("Survival", "one.realms.invalid"));
		assertEquals("1", RealmConnectionContext.idFor(server("Survival", "one.realms.invalid")));
		assertNull(RealmConnectionContext.idFor(server("Survival", "two.realms.invalid")));
		assertNull(RealmConnectionContext.idFor(server("Creative", "one.realms.invalid")));
	}

	@Test void ordinaryServerDoesNotUseRememberedRealm() {
		ServerData server = new ServerData("Shared Home", "example.invalid", ServerData.Type.OTHER);
		RealmConnectionContext.rememberConnection(realm(1, "Shared Home"), server);
		assertFalse(WorldContextResolver.isRealmServer(server));
		assertNull(RealmConnectionContext.idFor(server));
	}

	@Test void theRealmHooksAreRegisteredInTheBuiltMod() throws Exception {
		try (var input = getClass().getClassLoader().getResourceAsStream("wwaypoints.client.mixins.json")) {
			assertNotNull(input);
			String mixins = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
				.getAsJsonObject().getAsJsonArray("client").toString();
			assertTrue(mixins.contains("\"RealmsServerMixin\""));
			assertTrue(mixins.contains("\"RealmsServerListMixin\""));
		}
	}

	private static String join(RealmsServer realm, ServerData server) {
		WaypointStorage.finishPendingSaves();
		RealmConnectionContext.rememberConnection(realm, server);
		WorldContextResolver.separateRealm(server);
		WaypointStorage.setActiveLocation(WorldContextResolver.realmWorldLocation(server));
		return WaypointStorage.getActiveLocation().safeName();
	}

	private static RealmsServer realm(long id, String name) {
		RealmsServer realm = new RealmsServer();
		realm.id = id;
		realm.name = name;
		return realm;
	}

	private static ServerData server(String name, String address) {
		return new ServerData(name, address, ServerData.Type.REALM);
	}

	private static void save(String... ids) {
		List<Waypoint> waypoints = java.util.Arrays.stream(ids).map(id ->
			new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL)).toList();
		WaypointStorage.saveByDimensionId(WORLD_ID, OVERWORLD, waypoints, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), List.of());
	}

	private static List<String> ids() {
		return WaypointStorage.loadByDimensionId(WORLD_ID, OVERWORLD).waypoints().stream().map(Waypoint::getId).sorted().toList();
	}
}
*///?}
