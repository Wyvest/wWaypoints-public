package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class UiDropdownPlacementTest {
	@Test void limitsRowsToTheSpaceBelowATemplateTrigger() {
		assertEquals(new UiDropdownPlacement(137, 34, 6), UiDropdownPlacement.fit(107, 135, 360, 34, 10));
	}

	@Test void opensAboveWhenMoreRowsFitThere() {
		assertEquals(new UiDropdownPlacement(28, 34, 7), UiDropdownPlacement.fit(274, 302, 360, 34, 10));
	}
}
