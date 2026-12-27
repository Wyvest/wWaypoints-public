package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.compose.TextElement;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsDetachedStylistStateTest {
	@Test
	void applyingAStyleKeepsTheWaypointsOwnIcon() {
		LabelComposition preset = composition(IconElement.Source.FIRST_LETTER, "", 1.0F);
		LabelComposition edited = composition(IconElement.Source.CUSTOM, "home.png", 2.0F);
		LabelComposition updatedPreset = LabelCompositions.copyWithSourcedFieldsFrom(edited, preset);

		LabelComposition own = SettingsDetachedStylistState.ownContentAfterApply(updatedPreset, edited);

		assertNotNull(own);
		assertEquals(IconElement.Source.CUSTOM, own.icon.source);
		assertEquals("home.png", own.icon.customIconFile);
		assertEquals(2.0F, own.text.scale);
		assertEquals(IconElement.Source.FIRST_LETTER, updatedPreset.icon.source);
	}

	@Test
	void aWaypointWithoutItsOwnContentFollowsThePresetAgain() {
		LabelComposition preset = composition(IconElement.Source.FIRST_LETTER, "", 1.0F);
		LabelComposition edited = composition(IconElement.Source.FIRST_LETTER, "", 2.0F);
		assertNull(SettingsDetachedStylistState.ownContentAfterApply(
			LabelCompositions.copyWithSourcedFieldsFrom(edited, preset), edited));
	}

	private static LabelComposition composition(IconElement.Source source, String customFile, float textScale) {
		LabelComposition composition = new LabelComposition();
		composition.icon = new IconElement();
		composition.icon.source = source;
		composition.icon.customIconFile = customFile;
		composition.text = new TextElement();
		composition.text.scale = textScale;
		return composition;
	}
}
