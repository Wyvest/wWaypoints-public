package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SettingsSearchUtilTest {
	@Test
	void normalizeQueryTrimsAndLowercasesOnly() {
		assertEquals("label style", SettingsSearchUtil.normalizeQuery("  LaBeL Style  "));
		assertEquals("", SettingsSearchUtil.normalizeQuery(null));
	}

	@Test
	void normalizeTextCollapsesPunctuationIntoWordSpaces() {
		assertEquals("label fade 100", SettingsSearchUtil.normalizeText("Label-Fade: 100%"));
		assertEquals("abc 123", SettingsSearchUtil.normalizeText("  ABC___123  "));
		assertEquals("", SettingsSearchUtil.normalizeText(" -- "));
	}

	@Test
	void settingKeyCombinesPageSectionAndLabel() {
		assertEquals("general rendering show distance", SettingsSearchUtil.settingKey("General", "Rendering", "Show Distance"));
		assertEquals("show distance", SettingsSearchUtil.settingKey(null, null, "Show Distance"));
	}
}
