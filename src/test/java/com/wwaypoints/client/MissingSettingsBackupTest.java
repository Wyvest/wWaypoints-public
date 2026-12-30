package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelPresetStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MissingSettingsBackupTest {
	private static final String SETTINGS = "wwaypoints.json";
	private static final String TEMPLATES = "wwaypoints_templates.json";
	private static final String PRESETS = "wwaypoints_label_presets.json";
	@TempDir Path directory;

	@BeforeEach void useTemporaryGameDirectory() {
		ModPaths.setGameDirOverrideForTests(directory);
		SaveMigration.resetForTests();
		LabelPresetStore.resetForTests();
	}

	@AfterEach void restoreGameDirectory() {
		LabelPresetStore.resetForTests();
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void deletingTheSettingsStillResetsThemAndTheOldBackupSurvivesLaterSaves() throws Exception {
		saveCustomSettings();
		String good = Files.readString(config(SETTINGS + ".bak"));
		Files.delete(config(SETTINGS));

		ModConfig reset = ConfigStorage.load();
		assertFalse(reset.deathWaypoints, "deleting the file must still reset the settings");
		for (int i = 0; i < 3; i++) ConfigStorage.save(reset);

		assertEquals(List.of(good), kept(SETTINGS));
		assertFalse(ConfigStorage.load().deathWaypoints, "the old settings must not come back by themselves");
	}

	@Test void everyResetKeepsItsOwnBackup() throws Exception {
		for (int i = 0; i < 2; i++) {
			saveCustomSettings();
			Files.delete(config(SETTINGS));
			ConfigStorage.load();
		}
		assertEquals(2, kept(SETTINGS).size());
	}

	@Test void aMissingTemplateLibraryStartsEmptyAndKeepsItsBackup() throws Exception {
		assertTrue(WaypointTemplatesStorage.save(List.of(template("Bunker"))));
		assertTrue(WaypointTemplatesStorage.save(List.of(template("Bunker"))));
		Files.delete(config(TEMPLATES));

		assertEquals(List.of(), WaypointTemplatesStorage.load());
		assertTrue(WaypointTemplatesStorage.save(List.of(template("New"))));
		assertTrue(WaypointTemplatesStorage.save(List.of(template("New"), template("Newer"))));

		assertEquals(1, kept(TEMPLATES).size());
		assertTrue(kept(TEMPLATES).get(0).contains("Bunker"));
	}

	@Test void aMissingPresetLibraryKeepsItsBackup() throws Exception {
		Files.createDirectories(config(PRESETS).getParent());
		Files.writeString(config(PRESETS + ".bak"), "old presets");
		LabelPresetStore.ensureLoaded();
		assertEquals(List.of("old presets"), kept(PRESETS));
	}

	@Test void anOldInstallationDoesNotReplaceTheNewerBackup() throws Exception {
		saveCustomSettings();
		String good = Files.readString(config(SETTINGS + ".bak"));
		Files.move(config(SETTINGS), Files.createDirectories(ModPaths.legacyConfigDir()).resolve(SETTINGS));
		ModConfig loaded = ConfigStorage.load();
		assertTrue(loaded.deathWaypoints);
		ConfigStorage.save(loaded);
		ConfigStorage.save(loaded);
		assertEquals(List.of(good), kept(SETTINGS));
	}

	@Test void ordinaryStartsAndSavesKeepOneRotatingBackup() throws Exception {
		assertFalse(ConfigStorage.load().deathWaypoints);
		saveCustomSettings();
		assertTrue(ConfigStorage.load().deathWaypoints);
		assertTrue(Files.exists(config(SETTINGS + ".bak")));
		assertEquals(List.of(), kept(SETTINGS));
	}

	@Test void aDamagedSettingsFileStillLoadsItsBackup() throws Exception {
		saveCustomSettings();
		Files.writeString(config(SETTINGS), "{ damaged");
		assertTrue(ConfigStorage.load().deathWaypoints);
		assertEquals(List.of(), kept(SETTINGS));
	}

	private static void saveCustomSettings() {
		ModConfig custom = ConfigStorage.createDefaultConfig();
		custom.deathWaypoints = true;
		ConfigStorage.save(custom);
		ConfigStorage.save(custom);
	}

	private static WaypointTemplates.Template template(String name) {
		var template = new WaypointTemplates.Template();
		template.name = name;
		return template;
	}

	private static Path config(String name) {
		return ModPaths.configDir().resolve(name);
	}

	private static List<String> kept(String name) throws Exception {
		try (var files = Files.list(ModPaths.configDir())) {
			List<Path> found = files.filter(path -> path.getFileName().toString().matches(
				java.util.regex.Pattern.quote(name) + "\\.\\d{4}-.*\\.bak")).sorted().toList();
			List<String> contents = new java.util.ArrayList<>();
			for (Path path : found) contents.add(Files.readString(path));
			return contents;
		}
	}
}
