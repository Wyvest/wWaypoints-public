package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetailsLayoutCursorTest {
	@Test
	void startAtInitializesBothColumnsAndColorState() {
		DetailsLayoutCursor cursor = DetailsLayoutCursor.startAt(42);

		assertEquals(42, cursor.labelY);
		assertEquals(42, cursor.blockY);
		assertFalse(cursor.colorRowPlaced);
	}

	@Test
	void takeMethodsReturnCurrentPositionThenAdvanceColumn() {
		DetailsLayoutCursor cursor = DetailsLayoutCursor.startAt(10);

		assertEquals(10, cursor.takeLabelY(20, 5));
		assertEquals(35, cursor.labelY);
		assertEquals(10, cursor.blockY);

		assertEquals(10, cursor.takeBlockY(12, 3));
		assertEquals(25, cursor.blockY);
		assertEquals(35, cursor.labelY);
	}

	@Test
	void advanceBothFromMovesBothColumnsTogether() {
		DetailsLayoutCursor cursor = DetailsLayoutCursor.startAt(10);

		cursor.advanceBothFrom(40, 8, 6);

		assertEquals(54, cursor.labelY);
		assertEquals(54, cursor.blockY);
	}

	@Test
	void takeColorRowUsesExistingPaddingRuleAndMarksPlaced() {
		DetailsLayoutCursor cursor = DetailsLayoutCursor.startAt(20);

		assertEquals(20, cursor.takeColorRowY(16, 4));

		assertEquals(50, cursor.labelY);
		assertEquals(20, cursor.blockY);
		assertTrue(cursor.colorRowPlaced);
	}

	@Test
	void advanceAfterLabelCustomizeMovesOnlyActiveColumn() {
		DetailsLayoutCursor narrow = DetailsLayoutCursor.startAt(10);
		DetailsLayoutCursor wide = DetailsLayoutCursor.startAt(10);

		narrow.advanceAfterLabelCustomize(false, 40, 22, 8);
		wide.advanceAfterLabelCustomize(true, 40, 22, 8);

		assertEquals(70, narrow.labelY);
		assertEquals(10, narrow.blockY);
		assertEquals(10, wide.labelY);
		assertEquals(70, wide.blockY);
	}

	@Test
	void advanceAfterLabelCustomizeDoesNotMoveColumnBackwards() {
		DetailsLayoutCursor cursor = DetailsLayoutCursor.startAt(100);

		cursor.advanceAfterLabelCustomize(false, 40, 22, 8);
		cursor.advanceAfterLabelCustomize(true, 40, 22, 8);

		assertEquals(100, cursor.labelY);
		assertEquals(100, cursor.blockY);
	}
}
