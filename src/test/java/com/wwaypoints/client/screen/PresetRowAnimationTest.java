package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class PresetRowAnimationTest {
	@Test void scrollingMovesEveryRowByTheSameAmountWithoutReorderLag() {
		PresetRowAnimation rows = new PresetRowAnimation();
		for (int i = 0; i < 12; i++) rows.advance("row" + i, i * 74, true);
		for (double scroll : new double[]{28, 56, 12, 180, 0}) {
			for (int i = 0; i < 12; i++) {
				assertEquals(40 + i * 74 - Math.round(scroll), rows.screenY("row" + i, i * 74, 40, scroll));
			}
		}
	}

	@Test void drawingControlsAndHitTestingCannotAdvanceTheAnimation() {
		PresetRowAnimation rows = new PresetRowAnimation();
		rows.advance("row", 148, true);
		rows.advance("row", 74, true);
		double cardY = rows.screenY("row", 74, 40, 28);
		assertTrue(cardY > 40 + 74 - 28);
		assertTrue(cardY < 40 + 148 - 28);
		for (int read = 0; read < 10; read++) {
			assertEquals(cardY, rows.screenY("row", 74, 40, 28));
		}
		assertEquals(cardY - 28, rows.screenY("row", 74, 40, 56));
	}

	@Test void offscreenRowsSettleAndDisabledAnimationsSnap() {
		PresetRowAnimation rows = new PresetRowAnimation();
		rows.advance("row", 740, true);
		for (int frame = 0; frame < 60; frame++) rows.advance("row", 74, true);
		assertEquals(114, rows.screenY("row", 74, 40, 0));
		rows.advance("row", 148, false);
		assertEquals(188, rows.screenY("row", 148, 40, 0));
		rows.retainIds(Set.of());
		assertEquals(40, rows.screenY("row", 0, 40, 0));
	}
}
