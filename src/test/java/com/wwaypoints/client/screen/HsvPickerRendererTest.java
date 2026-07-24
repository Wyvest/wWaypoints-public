package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HsvPickerRendererTest {
	@Test
	void saturationSquareUsesOneColorSamplePerPixelColumn() {
		assertEquals(140, HsvPickerRenderer.saturationColumnCount(140));
		assertEquals(1, HsvPickerRenderer.saturationColumnCount(1));
	}
}
