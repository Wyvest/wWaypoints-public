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

	@Test
	void formatDistanceMatchesSettingsPreviewLabels() {
		assertEquals("0m", SettingsValueUtil.formatDistanceForUi(-5));
		assertEquals("999m", SettingsValueUtil.formatDistanceForUi(999));
		assertEquals("1.0K", SettingsValueUtil.formatDistanceForUi(1000));
		assertEquals("10K", SettingsValueUtil.formatDistanceForUi(9999));
		assertEquals("10K", SettingsValueUtil.formatDistanceForUi(10000));
		assertEquals("1.0M", SettingsValueUtil.formatDistanceForUi(1_000_000));
		assertEquals("10M", SettingsValueUtil.formatDistanceForUi(9_950_000));
	}
}
