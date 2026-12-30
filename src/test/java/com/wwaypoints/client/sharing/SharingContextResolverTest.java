package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharingContextResolverTest {
	@Test
	void buildsNickedSelfAliasWithoutAcceptingFormattedNames() {
		assertEquals("self:HopliteNick", SharingContextResolver.selfAlias("HopliteNick"));
		assertNull(SharingContextResolver.selfAlias("§bHopliteNick"));
	}

	@Test
	void acceptsOnlyAsciiMinecraftUsernamesWithinTheAllowedLength() {
		assertEquals("self:_a9", SharingContextResolver.selfAlias("_a9"));
		assertEquals("self:Abcdefghijklmno9", SharingContextResolver.selfAlias("Abcdefghijklmno9"));
		assertNull(SharingContextResolver.selfAlias(null));
		assertNull(SharingContextResolver.selfAlias("a9"));
		assertNull(SharingContextResolver.selfAlias("Abcdefghijklmno90"));
		assertNull(SharingContextResolver.selfAlias("Player-1"));
		assertNull(SharingContextResolver.selfAlias("Player\n"));
		assertNull(SharingContextResolver.selfAlias("Pl\u00e4yer"));
	}

	@Test
	void createsStableLanKeysFromHostAndWorld() {
		var identity = SharingContextResolver.lanIdentity("wSmoothie", "New World");

		assertEquals("lan:wsmoothie", identity.serverKey());
		assertEquals("lan:wsmoothie:new_world", identity.worldKey());
	}

	@Test
	void rejectsInvalidLanDescriptions() {
		assertNull(SharingContextResolver.lanIdentity("not a username", "New World"));
		assertNull(SharingContextResolver.lanIdentity("wSmoothie", "  "));
	}

	@Test
	void recognizesPrivateAndLocalServerAddresses() {
		assertTrue(SharingContextResolver.isLocalAddress("10.5.0.2:64412"));
		assertTrue(SharingContextResolver.isLocalAddress("192.168.1.20"));
		assertTrue(SharingContextResolver.isLocalAddress("172.20.0.4:25565"));
		assertTrue(SharingContextResolver.isLocalAddress("100.100.10.2:25565"));
		assertTrue(SharingContextResolver.isLocalAddress("[::1]:25565"));
		assertFalse(SharingContextResolver.isLocalAddress("hoplite.gg"));
		assertFalse(SharingContextResolver.isLocalAddress("8.8.8.8:25565"));
	}

	@Test
	void neverReusesAnAnswerForAnotherDimensionOrWorld() {
		String overworld = SharingContextResolver.place("server", "minecraft:overworld");
		assertTrue(SharingContextResolver.reusable(overworld, SharingContextResolver.place("server", "minecraft:overworld"), 0L));
		assertFalse(SharingContextResolver.reusable(overworld, SharingContextResolver.place("server", "minecraft:the_nether"), 0L));
		assertFalse(SharingContextResolver.reusable(overworld, SharingContextResolver.place("other", "minecraft:overworld"), 0L));
		assertFalse(SharingContextResolver.reusable(overworld, overworld, 50L));
	}
}
