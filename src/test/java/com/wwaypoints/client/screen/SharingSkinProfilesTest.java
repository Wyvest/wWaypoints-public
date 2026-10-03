package com.wwaypoints.client.screen;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SharingSkinProfilesTest {
	@Test
	void authenticatedLocalIdentityWorksWithoutATabListEntry() {
		UUID id = UUID.randomUUID();
		GameProfile local = new GameProfile(id, "wSmoothie");
		assertTrue(SharingSkinProfiles.isLocal("WSMOOTHIE", null, local));
		assertTrue(SharingSkinProfiles.isLocal("Nickname", id, local));
		assertFalse(SharingSkinProfiles.isLocal("wSmoothie", UUID.randomUUID(), local));
		assertFalse(SharingSkinProfiles.isLocal("AnotherPlayer", null, local));
	}

	@Test
	void onlyProfilesWithTextureDataCanSkipRemoteProfileLookup() {
		UUID id = UUID.randomUUID();
		assertFalse(SharingSkinProfiles.hasTextures(null));
		assertFalse(SharingSkinProfiles.hasTextures(new GameProfile(id, "Player")));
		//? if >=1.21.9 {
		var properties = com.google.common.collect.ArrayListMultimap.<String, Property>create();
		properties.put("textures", new Property("textures", "test-texture-data"));
		GameProfile textured = new GameProfile(id, "Player", new com.mojang.authlib.properties.PropertyMap(properties));
		//?} else {
		/*GameProfile textured = new GameProfile(id, "Player");
		textured.getProperties().put("textures", new Property("textures", "test-texture-data"));
		*///?}
		assertTrue(SharingSkinProfiles.hasTextures(textured));
		assertEquals(id, SharingSkinProfiles.id(textured));
	}
}
