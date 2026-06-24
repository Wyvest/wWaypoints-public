package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointPlayerSkinUtilTest {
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
}
