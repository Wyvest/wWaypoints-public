//? if >=26.2 {
package com.wwaypoints.client;

import com.mojang.realmsclient.dto.RealmsServer;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RealmWorldContextTest {
	@BeforeAll static void detectGameVersion() {
		SharedConstants.tryDetectVersion();
	}

	@AfterEach void clearContext() {
		RealmConnectionContext.clear();
	}

	@Test void resolvesRealmByNameAndOwnerInsteadOfItsChangingAddress() {
		RealmsServer selected = new RealmsServer();
		selected.id = 42L;
		selected.name = "Shared Home";
		selected.owner = "Alex";
		RealmConnectionContext.remember(selected);

		ServerData first = new ServerData("Shared Home", "address-one.realms.invalid", ServerData.Type.REALM);
		ServerData second = new ServerData("Shared Home", "address-two.realms.invalid", ServerData.Type.REALM);
		assertTrue(WorldContextResolver.isRealmServer(first));
		assertEquals("realm_Shared_Home_Alex", WorldContextResolver.realmWorldId(first));
		assertEquals(WorldContextResolver.realmWorldId(first), WorldContextResolver.realmWorldId(second));
		assertEquals(new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "Shared_Home_Alex"),
			WorldContextResolver.realmWorldLocation(second));
	}

	@Test void ordinaryServerDoesNotUseRememberedRealm() {
		RealmsServer selected = new RealmsServer();
		selected.name = "Shared Home";
		selected.owner = "Alex";
		RealmConnectionContext.remember(selected);
		ServerData server = new ServerData("Shared Home", "example.invalid", ServerData.Type.OTHER);
		assertFalse(WorldContextResolver.isRealmServer(server));
		assertNull(RealmConnectionContext.currentFor(server));
	}
}
//?}
