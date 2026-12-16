package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LanWorldIdentityTest {
	@Test void reusesWorldAcrossPortsAddressesAndWorldRenames() {
		var first = LanWorldIdentity.resolve(true, "Friend - Survival", "", "192.168.1.20:51234", 42);
		var next = LanWorldIdentity.resolve(true, "Friend - Renamed", null, "192.168.1.77:53891", 42);
		assertEquals(first.key(), next.key());
		assertTrue(first.automatic());
		assertEquals("Friend - Survival", first.label());
	}

	@Test void separatesSameNamedWorldsWithDifferentSeedsAndDifferentHosts() {
		var first = LanWorldIdentity.resolve(true, "Friend - New World", null, "10.0.0.1:5000", 42);
		assertNotEquals(first.key(), LanWorldIdentity.resolve(true, "Friend - New World", null, "10.0.0.1:5000", 43).key());
		assertNotEquals(first.key(), LanWorldIdentity.resolve(true, "Other - New World", null, "10.0.0.1:5000", 42).key());
	}

	@Test void seedlessWorldsUseTheAdvertisementAndKeepDirectConnectionsOptIn() {
		var first = LanWorldIdentity.withoutSeed(true, "Friend - A", "", "10.0.0.1:5000");
		assertEquals(first.key(), LanWorldIdentity.withoutSeed(false, "Saved", "Friend - A", "10.0.0.2:6000").key());
		assertNotEquals(first.key(), LanWorldIdentity.withoutSeed(true, "Friend - B", "", "10.0.0.1:5000").key());
		assertNotEquals(first.key(), LanWorldIdentity.resolve(true, "Friend - A", "", "10.0.0.1:5000", 0).key());
		assertFalse(LanWorldIdentity.withoutSeed(false, "Server", "", "10.0.0.1:5000").automatic());
		assertNull(LanWorldIdentity.withoutSeed(false, "Server", "", "example.com"));
	}

	@Test void doesNotUseLossyFilenameSanitizationForIdentity() {
		assertNotEquals(LanWorldIdentity.description("Friend - A B").world(), LanWorldIdentity.description("Friend - A_B").world());
		assertEquals("World - Part 2", LanWorldIdentity.description("Friend - World - Part 2").world());
	}

	@Test void directLocalServersKeepAddressBasedStorageUntilSelected() {
		var first = LanWorldIdentity.resolve(false, "My private server", "Welcome", "192.168.1.20:51234", 42);
		var next = LanWorldIdentity.resolve(false, "My private server", "Welcome", "192.168.1.20:53891", 42);
		assertFalse(first.automatic());
		assertEquals(first.key(), next.key());
		assertNull(LanWorldIdentity.resolve(false, "Friend - World", "Friend - World", "example.com", 42));
		assertNull(LanWorldIdentity.resolve(false, "Server", "", "8.8.8.8", 42));
	}

	@Test void recognizesMotdWhenJoiningThroughSavedServerEntry() {
		var advertised = LanWorldIdentity.resolve(true, "Friend - Survival", null, "10.0.0.1:5000", 42);
		var saved = LanWorldIdentity.resolve(false, "My friend", "Friend - Survival", "10.0.0.1:6000", 42);
		assertEquals(advertised.key(), saved.key());
		assertTrue(saved.automatic());
	}

	@Test void lanWithoutDescriptionStillSurvivesPortChanges() {
		assertEquals(LanWorldIdentity.resolve(true, "LAN Server", "", "10.0.0.1:5000", 42).key(),
			LanWorldIdentity.resolve(true, "LAN Server", "", "10.0.0.1:6000", 42).key());
	}

	@Test void validatesLocalAddressesWithoutTreatingDomainPrefixesAsLan() {
		for (String address : new String[]{"10.1.2.3:5000", "172.16.1.1", "192.168.1.1", "127.0.0.1", "[::1]:5000", "[fd00::1]:5000", "[fe80::1]:5000", "100.64.1.2"}) {
			assertNotNull(LanWorldIdentity.localHost(address), address);
		}
		for (String address : new String[]{"fdserver.example", "10.example.com", "192.168.1.999", "192.168.1.2:99999", "[::1]:oops", "172.32.1.1", "8.8.8.8", ""}) {
			assertNull(LanWorldIdentity.localHost(address), address);
		}
	}
}
