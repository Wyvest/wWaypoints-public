package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SettingsFileUtilTest {
	@Test
	void suggestedSettingsFileNameFallsBackWithoutMinecraftUser() {
		assertEquals("wwaypoints.wsettings", SettingsFileUtil.suggestedSettingsFileName(null));
	}

}
