package com.wwaypoints.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextInkMetricsTest {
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
