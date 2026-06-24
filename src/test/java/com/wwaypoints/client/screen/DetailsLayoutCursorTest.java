package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DetailsLayoutCursorTest {
	@Test
	void startAtInitializesBothColumnsAndColorState() {
		DetailsLayoutCursor cursor = DetailsLayoutCursor.startAt(42);

		assertEquals(42, cursor.labelY);
		assertEquals(42, cursor.blockY);
		assertFalse(cursor.colorRowPlaced);
	}
}
