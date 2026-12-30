package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.TextElement;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsComposerTransformModelTest {
	@Test
	void pressingASideHandleOutsideASmallShapeDoesNotResizeIt() {
		// The handle is drawn 9 pixels outside a shape that is 5 pixels wide from its center.
		assertEquals(1.0F, SettingsComposerTransformModel.sideResizeFactor(5.0F, 1, 14.0, 14.0));
		assertEquals(1.0F, SettingsComposerTransformModel.sideResizeFactor(5.0F, -1, -14.0, -14.0));
	}

	@Test
	void theDraggedSideFollowsThePointerAtEveryZoom() {
		for (float half : new float[]{5.0F, 40.0F}) {
			for (int moved = -3; moved <= 3; moved++) {
				float expected = (half + moved) / half;
				assertEquals(expected, SettingsComposerTransformModel.sideResizeFactor(half, 1, half + 9, half + 9 + moved), 1.0E-5F);
				assertEquals(expected, SettingsComposerTransformModel.sideResizeFactor(half, -1, -half - 9, -half - 9 - moved), 1.0E-5F);
			}
		}
		assertEquals(0.05F, SettingsComposerTransformModel.sideResizeFactor(5.0F, 1, 14.0, -200.0));
		assertEquals(16.0F, SettingsComposerTransformModel.sideResizeFactor(5.0F, 1, 14.0, 900.0));
	}

	@Test
	void compositionCenteringPreservesRelativeElementOffsets() {
		LabelComposition composition = new LabelComposition();
		composition.icon = new IconElement();
		composition.text = new TextElement();
		composition.groupOffsetX = 12.0F;
		composition.icon.offsetX = -10.0F;
		composition.text.offsetX = 6.0F;

		float relativeOffset = composition.text.offsetX - composition.icon.offsetX;

		assertTrue(SettingsComposerTransformModel.applyCompositionCenter(composition, 7.0F, 0.0F, true, false));
		assertEquals(5.0F, composition.groupOffsetX);
		assertEquals(-10.0F, composition.icon.offsetX);
		assertEquals(6.0F, composition.text.offsetX);
		assertEquals(relativeOffset, composition.text.offsetX - composition.icon.offsetX);
	}

	@Test
	void compositionCenteringIsIdempotentAtOrigin() {
		LabelComposition composition = new LabelComposition();
		composition.groupOffsetX = 3.0F;
		composition.groupOffsetY = -4.0F;

		assertFalse(SettingsComposerTransformModel.applyCompositionCenter(composition, 0.0F, 0.0F, true, true));
		assertEquals(3.0F, composition.groupOffsetX);
		assertEquals(-4.0F, composition.groupOffsetY);
	}
}
