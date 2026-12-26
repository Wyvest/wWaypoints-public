package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportFileUtilTest {
	@TempDir
	Path temp;

	@Test
	void addingTheExtensionNeverReplacesAFileThePlayerDidNotChoose() throws Exception {
		Path existing = Files.writeString(temp.resolve("Tower.wtemplate"), "older");
		ExportFileUtil.Target target = ExportFileUtil.saveTarget(FileDialogPick.picked(temp.resolve("Tower"), true), ".wtemplate");
		assertEquals(existing, target.path());
		assertThrows(FileAlreadyExistsException.class, () -> ExportFileUtil.writeText(target, "newer"));
		assertEquals("older", Files.readString(existing));

		ExportFileUtil.Target unused = ExportFileUtil.saveTarget(FileDialogPick.picked(temp.resolve("folder/New"), false), ".wtemplate");
		ExportFileUtil.writeText(unused, "new");
		assertEquals("new", Files.readString(temp.resolve("folder/New.wtemplate")));
	}

	@Test
	void theExactFileIsReplacedOnlyWhenTheDialogConfirmedIt() throws Exception {
		Path existing = Files.writeString(temp.resolve("Tower.WTEMPLATE"), "older and longer");
		var unapproved = ExportFileUtil.saveTarget(FileDialogPick.picked(existing, false), ".wtemplate");
		assertThrows(FileAlreadyExistsException.class, () -> ExportFileUtil.writeText(unapproved, "newer"));
		assertEquals("older and longer", Files.readString(existing));

		ExportFileUtil.writeText(ExportFileUtil.saveTarget(FileDialogPick.picked(existing, true), ".wtemplate"), "newer");
		assertEquals("newer", Files.readString(existing));
	}

	@Test
	void aDialogOnlyConfirmsAFileItCouldAskAbout() throws Exception {
		Path existing = Files.writeString(temp.resolve("old.zip"), "old");
		assertTrue(FileDialogPick.pickedFrom(existing, true).replaceConfirmed());
		assertFalse(FileDialogPick.pickedFrom(existing, false).replaceConfirmed());
		assertFalse(FileDialogPick.pickedFrom(temp.resolve("new.zip"), true).replaceConfirmed());
		assertTrue(FileDialogPick.awtAsks("Windows 11"));
		assertTrue(FileDialogPick.awtAsks("Mac OS X"));
		assertFalse(FileDialogPick.awtAsks("Linux"));
	}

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
