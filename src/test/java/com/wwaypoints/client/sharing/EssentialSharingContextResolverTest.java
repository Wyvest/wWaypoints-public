package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EssentialSharingContextResolverTest {
	private static final UUID HOST = UUID.fromString("12345678-1234-4234-8234-1234567890ab");

	@Test
	void hostAndGuestResolveTheSameWorldIdentity() {
		var host = EssentialSharingContextResolver.identity(HOST, "Friends Survival");
		var guest = EssentialSharingContextResolver.identity(HOST, "Friends Survival");

		assertEquals(host, guest);
	}

	@Test
	void differentWorldsFromTheSameHostStayIsolated() {
		var survival = EssentialSharingContextResolver.identity(HOST, "Friends Survival");
		var creative = EssentialSharingContextResolver.identity(HOST, "Creative Builds");

		assertEquals(survival.serverKey(), creative.serverKey());
		assertNotEquals(survival.worldKey(), creative.worldKey());
	}

	@Test
	void parsesOnlyEssentialSpsAddresses() {
		assertEquals(HOST, EssentialSharingContextResolver.hostFromAddress(HOST + ".essential-sps"));
		assertEquals(HOST, EssentialSharingContextResolver.hostFromAddress(HOST + ".essential-sps:25565"));
		assertNull(EssentialSharingContextResolver.hostFromAddress("play.example.net"));
	}
}
