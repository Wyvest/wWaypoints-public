package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SettingsFileUtilTest {
	@Test
	void suggestedSettingsFileNameFallsBackWithoutMinecraftUser() {
		assertEquals("wwaypoints.wsettings", SettingsFileUtil.suggestedSettingsFileName(null));
	}

	@Test
	void ensureExtensionAppendsMissingExtensionCaseInsensitively() {
		assertNull(SettingsFileUtil.ensureExtension(null, ".wsettings"));
		assertEquals(Path.of("settings.wsettings"), SettingsFileUtil.ensureExtension(Path.of("settings"), ".wsettings"));
		assertEquals(Path.of("settings.WSETTINGS"), SettingsFileUtil.ensureExtension(Path.of("settings.WSETTINGS"), ".wsettings"));
		assertEquals(Path.of("settings"), SettingsFileUtil.ensureExtension(Path.of("settings"), ""));
	}
}
