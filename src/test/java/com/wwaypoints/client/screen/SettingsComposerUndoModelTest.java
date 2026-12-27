package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.compose.LabelComposition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsComposerUndoModelTest {
	private static LabelComposition layout(float x) {
		LabelComposition composition = new LabelComposition();
		composition.groupOffsetX = x;
		return composition;
	}

	private static SettingsComposerUndoModel editedPresetA() {
		var model = new SettingsComposerUndoModel(10);
		model.forTarget("preset:a").beginTransaction(layout(1));
		model.forTarget("preset:a").endTransaction(layout(2));
		return model;
	}

	@Test
	void undoAndRedoStayWithTheEditedPreset() {
		var model = editedPresetA();
		assertEquals(1, model.forTarget("preset:a").undo(layout(2)).groupOffsetX);
		assertEquals(2, model.forTarget("preset:a").redo(layout(1)).groupOffsetX);
	}

	@Test
	void anotherPresetNeverReceivesEarlierHistory() {
		assertNull(editedPresetA().forTarget("preset:b").undo(layout(50)));

		var undone = editedPresetA();
		assertNotNull(undone.forTarget("preset:a").undo(layout(2)));
		assertNull(undone.forTarget("preset:b").redo(layout(50)));
	}

	@Test
	void aDragLeftOpenOnOnePresetIsNotRecordedOnTheNext() {
		var model = new SettingsComposerUndoModel(10);
		model.forTarget("preset:a").beginTransaction(layout(1));
		model.forTarget("preset:b").endTransaction(layout(50));
		assertNull(model.forTarget("preset:b").undo(layout(50)));
	}

	@Test
	void theNewPresetKeepsItsOwnHistory() {
		var model = editedPresetA();
		model.forTarget("preset:b").beginTransaction(layout(50));
		model.forTarget("preset:b").endTransaction(layout(51));
		assertEquals(50, model.forTarget("preset:b").undo(layout(51)).groupOffsetX);
		assertNull(model.forTarget("preset:b").undo(layout(50)));
	}
}
