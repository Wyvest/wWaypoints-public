package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SettingsValueUtilTest {
	@Test
	void sanitizeDefaultNameInputPreservesCustomTextAndClearsPlaceholders() {
		assertEquals("", SettingsValueUtil.sanitizeDefaultNameInput(null));
		assertEquals("", SettingsValueUtil.sanitizeDefaultNameInput(" <default name> "));
		assertEquals("", SettingsValueUtil.sanitizeDefaultNameInput("<DEFAULT EMPTY>"));
		assertEquals("Home", SettingsValueUtil.sanitizeDefaultNameInput(" Home "));
		assertEquals("x".repeat(129), SettingsValueUtil.sanitizeDefaultNameInput("x".repeat(129)));
	}

	@Test
	void strictRgbAcceptsOnlySixDigitHexWithOptionalHash() {
		assertEquals(0x12ABEF, SettingsValueUtil.parseStrictRgb("#12ABEF"));
		assertEquals(0x00FF00, SettingsValueUtil.parseStrictRgb("00ff00"));
		assertNull(SettingsValueUtil.parseStrictRgb("#abc"));
		assertNull(SettingsValueUtil.parseStrictRgb("0x00ff00"));
		assertNull(SettingsValueUtil.parseStrictRgb("not-a-color"));
	}
}
