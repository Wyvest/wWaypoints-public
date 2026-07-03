package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportFileUtilTest {
	@Test
	void ensureExtensionPreservesExistingSettingsAndPresetBehavior() {
		assertNull(ExportFileUtil.ensureExtension(null, ".wsettings"));
		assertEquals(Path.of("settings.wsettings"), ExportFileUtil.ensureExtension(Path.of("settings"), ".wsettings"));
		assertEquals(Path.of("settings.WSETTINGS"), ExportFileUtil.ensureExtension(Path.of("settings.WSETTINGS"), ".wsettings"));
		assertEquals(Path.of("preset.wpreset"), ExportFileUtil.ensureExtension(Path.of("preset"), ".wpreset"));
		assertEquals(Path.of("template.wtemplate"), ExportFileUtil.ensureExtension(Path.of("template"), ".wtemplate"));
		assertEquals(Path.of("preset"), ExportFileUtil.ensureExtension(Path.of("preset"), ""));
		assertEquals(Path.of("preset"), ExportFileUtil.ensureExtension(Path.of("preset"), null));
	}

	@Test
	void hasExtensionChecksCaseInsensitively() {
		assertTrue(ExportFileUtil.hasExtension("settings.WSETTINGS", ".wsettings"));
		assertTrue(ExportFileUtil.hasExtension("preset.wpreset", ".wpreset"));
		assertTrue(ExportFileUtil.hasExtension("template.WTEMPLATE", ".wtemplate"));
		assertTrue(ExportFileUtil.hasExtension("waypoints.WWAYPOINT", ".wwaypoint"));
		assertFalse(ExportFileUtil.hasExtension("waypoints.json", ".wwaypoint"));
		assertFalse(ExportFileUtil.hasExtension(null, ".wwaypoint"));
		assertFalse(ExportFileUtil.hasExtension("waypoints", ""));
	}
}
