package com.wwaypoints.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextInkMetricsTest {
    @Test
    void glyphPaddingDoesNotShiftOrShrinkTheVisibleLetter() {
        TextInkBounds ink = TextInkMetrics.scanBitmapInkBounds(8, 8,
            (x, y) -> x >= 1 && x <= 5 && y >= 1 && y <= 7 ? 255 : 0);
        assertEquals(1, ink.left);
        assertEquals(1, ink.top);
        assertEquals(5, ink.width());
        assertEquals(7, ink.height());
    }

	@Test
	void fallbackUsesFontLineHeightInsteadOfOnePixel() {
		TextInkBounds bounds = TextInkMetrics.fallbackTextInkBounds(5, 9, false);

		assertEquals(5, bounds.width());
		assertEquals(9, bounds.height());
	}

	@Test
	void shadowExpandsFallbackBoundsByOnePixel() {
		TextInkBounds bounds = TextInkMetrics.fallbackTextInkBounds(5, 9, true);

		assertEquals(6, bounds.width());
		assertEquals(10, bounds.height());
	}

	@Test
	void textNormalizationPreservesVanillaScale() {
		assertEquals(16.0F / 9.0F, TextInkMetrics.normalizeToHeight(16.0F, 9), 0.0001F);
	}

	@Test
	void textNormalizationAdaptsToActiveFontHeight() {
		assertEquals(1.0F, TextInkMetrics.normalizeToHeight(16.0F, 16), 0.0001F);
		assertEquals(0.8F, TextInkMetrics.normalizeToHeight(16.0F, 20), 0.0001F);
	}

	@Test
	void firstLetterFitRejectsTransientOnePixelHeight() {
		float fit = FirstLetterIconMath.fitScale(16.0F, 5, 1, 9);

		assertEquals(16.0F / 7.0F, fit, 0.0001F);
		assertTrue(fit < 2.5F);
	}

	@Test
	void firstLetterFitPreservesNormalVanillaBounds() {
		assertEquals(16.0F / 7.0F, FirstLetterIconMath.fitScale(16.0F, 5, 7, 9), 0.0001F);
		assertEquals(2.0F, FirstLetterIconMath.fitScale(16.0F, 6, 8, 9), 0.0001F);
	}
}
