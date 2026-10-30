package com.wwaypoints.client.screen;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SharingSkinProfilesTest {
	@Test
	void ownPortraitNeverUsesTheServersNickedProfileEvenWhileLoginTexturesArePending() {
		UUID id = UUID.randomUUID();
		GameProfile account = new GameProfile(id, "wSmoothie");
		GameProfile nicked = new GameProfile(id, "ServerNickname");
		assertSame(account, SharingSkinProfiles.portraitProfile(true, account, nicked));
		assertNull(SharingSkinProfiles.portraitProfile(true, null, nicked),
			"Waiting for account textures must not substitute the server's nick profile");
		assertSame(nicked, SharingSkinProfiles.portraitProfile(false, account, nicked),
			"Other players retain their existing tab-profile skin resolution");
	}

	@Test
	void ownSkinCacheFollowsAuthenticatedUuidAndCannotReuseANickedNameEntry() {
		UUID id = UUID.randomUUID();
		String accountKey = SharingSkinProfiles.skinCacheKey("wSmoothie", id);
		assertEquals(accountKey, SharingSkinProfiles.skinCacheKey("ServerNickname", id));
		assertNotEquals(accountKey, SharingSkinProfiles.skinCacheKey("wSmoothie", null));
		assertNotEquals(accountKey, SharingSkinProfiles.skinCacheKey("wSmoothie", UUID.randomUUID()));
		assertEquals(SharingSkinProfiles.skinCacheKey("WSMOOTHIE", null), SharingSkinProfiles.skinCacheKey("wSmoothie", null));
	}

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
