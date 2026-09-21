package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HopliteNetworkTest {
	@Test
	void supportedAlternativesShareTheMainNetwork() {
		for (int i = 1; i <= 5; i++) {
			String alias = "alternative-" + i + ".hoplite.gg";
			assertTrue(HopliteNetwork.isAddress(alias));
			assertTrue(HopliteNetwork.sameNetwork("hoplite.gg", alias));
			assertTrue(HopliteNetwork.sameNetwork(alias, "alternative-5.hoplite.gg"));
		}
		assertTrue(HopliteNetwork.sameNetwork(" HOPLITE.GG.:25565 ", "play.hoplite.gg"));
	}

	@Test
	void rejectsLookalikesMalformedNamesAndUnknownEndpoints() {
		for (String other : new String[] {"nothoplite.gg", "hoplite.gg.example.com", "hoplite.gg/",
			"user@hoplite.gg", ".hoplite.gg", "a..hoplite.gg", "-a.hoplite.gg", "a-.hoplite.gg",
			"hoplite.gg:0", "hoplite.gg:65536", "hoplite.gg:abc", "hoplite.gg:25565:25565", "127.0.0.1", ""}) {
			assertFalse(HopliteNetwork.isAddress(other), other);
			assertFalse(HopliteNetwork.sameNetwork("hoplite.gg", other), other);
		}
		assertFalse(HopliteNetwork.sameNetwork("hoplite.gg", "hoplite.gg:25566"));
		assertFalse(HopliteNetwork.sameNetwork(null, null));
		assertFalse(HopliteNetwork.sameNetwork("", ""));
	}

	@Test
	void unrelatedServersAndCustomPortsRetainExactIdentity() {
		assertTrue(HopliteNetwork.sameNetwork("example.com", "example.com"));
		assertFalse(HopliteNetwork.sameNetwork("a.example.com", "b.example.com"));
		assertTrue(HopliteNetwork.isAddress("hoplite.gg:25566"));
		assertTrue(HopliteNetwork.sameNetwork("hoplite.gg:25566", "hoplite.gg:25566"));
		assertFalse(HopliteNetwork.sameNetwork("hoplite.gg:25566", "play.hoplite.gg:25566"));
	}
}
