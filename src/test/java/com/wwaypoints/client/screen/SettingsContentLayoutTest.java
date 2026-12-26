package com.wwaypoints.client.screen;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsContentLayoutTest {
	private static final int TOP = 60;
	private static final int BOTTOM = 300;

	private static RowActionTarget hit(RowActionTarget target, int mouseY) {
		return SettingsContentLayout.rowActionTargetAt(List.of(target), 150, mouseY, 0, TOP, BOTTOM);
	}

	@Test
	void aRowCutOffByThePaneOnlyTakesClicksInsideIt() {
		var top = new RowActionTarget(100, 45, 200, 30, () -> {});
		assertNull(hit(top, 50));
		assertNull(hit(top, 59));
		assertSame(top, hit(top, 60));
		assertSame(top, hit(top, 70));

		var bottom = new RowActionTarget(100, 290, 200, 30, () -> {});
		assertSame(bottom, hit(bottom, 299));
		assertNull(hit(bottom, 300));
		assertNull(hit(bottom, 310));
	}
}
