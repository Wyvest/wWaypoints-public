package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointPlayerSkinUtilTest {
	@Test
	void lanIdentityDoesNotReplaceTheVerifiedSkinProfile() {
		UUID online = UUID.fromString("12345678-1234-4234-8234-1234567890ab");
		UUID offline = UUID.nameUUIDFromBytes("OfflinePlayer:Player".getBytes(java.nio.charset.StandardCharsets.UTF_8));
		assertEquals(online, WaypointPlayerSkinUtil.remoteProfileUuid(online, offline));
		assertNull(WaypointPlayerSkinUtil.remoteProfileUuid(null, offline));
		assertNull(WaypointPlayerSkinUtil.remoteProfileUuid(offline, offline));
		assertEquals(online, WaypointPlayerSkinUtil.remoteProfileUuid(null, online));
	}

	//? if >=1.20.2 {
	@Test
	void anOfflineDefaultFaceStillNeedsRemoteResolution() {
		UUID offline = UUID.nameUUIDFromBytes("OfflinePlayer:Player".getBytes(java.nio.charset.StandardCharsets.UTF_8));
		assertTrue(WaypointPlayerSkinUtil.isLikelyDefaultRemoteSkin(
			net.minecraft.client.resources.DefaultPlayerSkin.get(offline), offline, null));
	}
	//?}

	@Test
	void minecraftNameValidationMatchesSkinLookupRules() {
		assertTrue(WaypointPlayerSkinUtil.isLikelyMinecraftName("Steve_123"));
		assertTrue(WaypointPlayerSkinUtil.isLikelyMinecraftName(" abc "));
		assertFalse(WaypointPlayerSkinUtil.isLikelyMinecraftName("ab"));
		assertFalse(WaypointPlayerSkinUtil.isLikelyMinecraftName("abcdefghijklmnopq"));
		assertFalse(WaypointPlayerSkinUtil.isLikelyMinecraftName("bad-name"));
		assertFalse(WaypointPlayerSkinUtil.isLikelyMinecraftName(null));
	}

	@Test
	void uuidParserAcceptsDashedAndUndashedValues() {
		UUID expected = UUID.fromString("12345678-1234-1234-1234-1234567890ab");

		assertEquals(expected, WaypointPlayerSkinUtil.parseUuidOrNull("12345678-1234-1234-1234-1234567890ab"));
		assertEquals(expected, WaypointPlayerSkinUtil.parseUuidOrNull("123456781234123412341234567890ab"));
		assertNull(WaypointPlayerSkinUtil.parseUuidOrNull("not-a-uuid"));
		assertNull(WaypointPlayerSkinUtil.parseUuidOrNull(null));
	}

	@Test
	void mojangProfileResponseProvidesTheOnlineUuid() {
		UUID expected = UUID.fromString("12345678-1234-1234-1234-1234567890ab");

		assertEquals(expected, MinecraftProfileLookup.parseUuid(
			"{\"id\":\"123456781234123412341234567890ab\",\"name\":\"Player\"}"));
		assertNull(MinecraftProfileLookup.parseUuid("{}"));
		assertNull(MinecraftProfileLookup.parseUuid("not-json"));
	}
}
