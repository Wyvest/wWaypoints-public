package com.wwaypoints.client.screen;

import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsComposerSnapModelTest {
	private static final int[] CANVAS = {0, 0, 1000, 1000};
	private static final float[] SIZE = {0, 0, 0, 40};
	private static final float[] START = {0, 0, 0, 200};

	private static float[] snapX(float left, Set<String> selection) {
		return SettingsComposerSnapModel.pickSnapX(left, left + 5, left + 10, 4, 500, CANVAS, 0,
			selection, SettingsComposerSelectionModel::kindForIndex, START, SIZE, SIZE);
	}

	private static float[] snapY(float top, Set<String> selection) {
		return SettingsComposerSnapModel.pickSnapY(top, top + 5, top + 10, 4, 500, CANVAS, 0,
			selection, SettingsComposerSelectionModel::kindForIndex, START, SIZE, SIZE);
	}

	@Test
	void otherLayersSnapToTheShapesEdgesAndCenter() {
		// The shape spans 200 to 240, so its center is 220.
		assertEquals(200, snapX(202, Set.of("text"))[1]);
		assertEquals(220, snapX(213, Set.of("text"))[1]);
		assertEquals(200, snapY(202, Set.of("text"))[1]);
		assertEquals(220, snapY(213, Set.of("text"))[1]);
	}

	@Test
	void theShapeDoesNotSnapToItself() {
		assertTrue(Float.isNaN(snapX(202, Set.of("shape"))[0]));
		assertTrue(Float.isNaN(snapY(213, Set.of("shape"))[0]));
	}
}
