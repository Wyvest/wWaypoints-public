package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.SaveMigration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabelPresetStoreRevisionTest {
	@TempDir
	Path gameDir;

	@AfterEach
	void tearDown() {
		LabelPresetStore.resetForTests();
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void revisionStaysStableAcrossReadsAndAdvancesOnMutations() {
		ModPaths.setGameDirOverrideForTests(gameDir);
		LabelPresetStore.resetForTests();
		assertFalse(LabelPresetStore.isLoaded());

		long beforeLoad = LabelPresetStore.revision();
		LabelPresetStore.ensureLoaded();
		assertTrue(LabelPresetStore.isLoaded());
		long afterLoad = LabelPresetStore.revision();
		assertNotEquals(beforeLoad, afterLoad);

		// Repeated read calls must not advance the revision.
		LabelPresetStore.ensureLoaded();
		LabelPresetStore.defaultPresetId();
		LabelPresetStore.myPresets();
		assertEquals(afterLoad, LabelPresetStore.revision());

		LabelPreset created = LabelPresetStore.createFromBuiltIn("builtin.icon", "Test Preset");
		assertNotNull(created);
		long afterCreate = LabelPresetStore.revision();
		assertNotEquals(afterLoad, afterCreate);

		assertTrue(LabelPresetStore.renamePreset(created.id, "Renamed Preset"));
		long afterRename = LabelPresetStore.revision();
		assertNotEquals(afterCreate, afterRename);

		assertTrue(LabelPresetStore.deletePreset(created.id));
		long afterDelete = LabelPresetStore.revision();
		assertNotEquals(afterRename, afterDelete);

		LabelPresetStore.resetForTests();
		assertFalse(LabelPresetStore.isLoaded());
		assertNotEquals(afterDelete, LabelPresetStore.revision());
	}
}
