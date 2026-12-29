package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.TestMouseEvents;
import com.wwaypoints.client.label.compose.LabelComposition;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsComposerUndoModelTest {
	private static SettingsComposerUndoModel.State layout(float x) {
		return state(x, 2.5F, 2.0F, 1.0F);
	}

	private static SettingsComposerUndoModel.State state(float x, float height, Float fadeStart, Float fadeEnd) {
		LabelComposition composition = new LabelComposition();
		composition.groupOffsetX = x;
		return new SettingsComposerUndoModel.State(composition, height, fadeStart, fadeEnd);
	}

	@Test
	void labelHeightAndFadeAreTheirOwnUndoSteps() {
		var model = new SettingsComposerUndoModel(10);
		var original = state(1, 2.5F, 2.0F, 1.0F);
		var moved = state(5, 2.5F, 2.0F, 1.0F);
		var raised = state(5, 4.0F, 2.0F, 1.0F);
		var faded = state(5, 4.0F, 8.0F, 3.0F);
		model.beginTransaction(original);
		model.endTransaction(moved);
		model.beginTransaction(moved);
		model.recordIfChanged(state(5, 3.0F, 2.0F, 1.0F));
		model.endTransaction(raised);
		model.recordIfChanged(faded);

		assertState(raised, model.undo(faded));
		assertState(moved, model.undo(raised));
		assertState(original, model.undo(moved));
		assertNull(model.undo(original));
		assertState(moved, model.redo(original));
		assertState(raised, model.redo(moved));
		assertState(faded, model.redo(raised));
	}

	@Test
	void undoWritesOnlyTheLayersHeightAndFadeBackToTheSettings() {
		ModConfig config = new ModConfig();
		config.labelStylistPreviewColorRgb = 0x123456;
		config.labelStylistCenterWhenDone = false;

		state(7, 4.0F, 8.0F, 3.0F).applyTo(config);

		assertState(state(7, 4.0F, 8.0F, 3.0F), SettingsComposerUndoModel.State.of(config, config.defaultLabelComposition));
		assertEquals(0x123456, config.labelStylistPreviewColorRgb);
		assertFalse(config.labelStylistCenterWhenDone);
	}

	@Test
	void draggingTheFadeRangeIsOneChange() {
		List<String> events = new ArrayList<>();
		UiRangeSlider slider = new UiRangeSlider(0, 0, 200, 20, 0, 10, 0.1F, 1, () -> 8.0F, () -> 3.0F,
			(start, end) -> events.add("change"), Component::empty)
			.withLifecycle(() -> events.add("begin"), () -> events.add("end"));

		slider.mouseClicked(TestMouseEvents.leftClick(20, 17), false);
		slider.mouseDragged(TestMouseEvents.leftClick(30, 17), 10, 0);
		slider.mouseReleased(TestMouseEvents.leftClick(30, 17));
		slider.mouseReleased(TestMouseEvents.leftClick(30, 17));

		assertEquals(List.of("begin", "change", "change", "end"), events);
	}

	private static void assertState(SettingsComposerUndoModel.State expected, SettingsComposerUndoModel.State actual) {
		assertEquals(expected.composition().groupOffsetX, actual.composition().groupOffsetX);
		assertEquals(expected.labelHeight(), actual.labelHeight());
		assertEquals(expected.fadeStart(), actual.fadeStart());
		assertEquals(expected.fadeEnd(), actual.fadeEnd());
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
		assertEquals(1, model.forTarget("preset:a").undo(layout(2)).composition().groupOffsetX);
		assertEquals(2, model.forTarget("preset:a").redo(layout(1)).composition().groupOffsetX);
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
		assertEquals(50, model.forTarget("preset:b").undo(layout(51)).composition().groupOffsetX);
		assertNull(model.forTarget("preset:b").undo(layout(50)));
	}
}
