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
