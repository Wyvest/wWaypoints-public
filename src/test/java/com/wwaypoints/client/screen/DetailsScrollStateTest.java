package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetailsScrollStateTest {
	@Test
	void addCapturesInitialWidgetStateAndColumn() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 2, 3, 4);
		widget.visible = true;
		widget.active = false;

		state.add(widget, DetailsColumn.BLOCK, 42);

		assertFalse(state.isEmpty());
		assertEquals(1, state.widgets().size());
		assertEquals(DetailsColumn.BLOCK, state.column(widget));
		assertEquals(42, state.baseY(widget));
		assertEquals(42, state.baseYOr(widget, 99));
		assertTrue(state.desiredVisible(widget));
		assertFalse(state.desiredActive(widget));
	}

	@Test
	void defaultsMissingWidgetsToCurrentWidgetStateAndLabelColumn() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 2, 3, 4);
		widget.visible = false;
		widget.active = true;

		assertEquals(DetailsColumn.LABEL, state.column(widget));
		assertNull(state.baseY(widget));
		assertEquals(99, state.baseYOr(widget, 99));
		assertFalse(state.desiredVisible(widget));
		assertTrue(state.desiredActive(widget));
	}

	@Test
	void snapshotUpdatesDesiredStateWithoutChangingBaseYOrColumn() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 2, 3, 4);

		state.add(widget, null, 42);
		widget.visible = false;
		widget.active = true;
		state.snapshotDesiredState();

		assertEquals(DetailsColumn.LABEL, state.column(widget));
		assertEquals(42, state.baseY(widget));
		assertFalse(state.desiredVisible(widget));
		assertTrue(state.desiredActive(widget));
	}

	@Test
	void clearRemovesAllRememberedState() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 2, 3, 4);

		state.add(widget, DetailsColumn.FULL, 42);
		state.clear();

		assertTrue(state.isEmpty());
		assertEquals(DetailsColumn.LABEL, state.column(widget));
		assertNull(state.baseY(widget));
	}

	@Test
	void applyScrollPositionsMovesWidgetAndKeepsVisibleActiveInsideViewport() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 0, 3, 10);
		widget.visible = true;
		widget.active = true;

		state.add(widget, DetailsColumn.LABEL, 42);
		state.applyScrollPositions(2.4, 30, 60);

		assertEquals(40, widget.getY());
		assertTrue(widget.visible);
		assertTrue(widget.active);
	}

	@Test
	void applyScrollPositionsUsesExistingInclusiveViewportEdges() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget topEdge = new SpacerWidget(1, 0, 3, 10);
		SpacerWidget bottomEdge = new SpacerWidget(1, 0, 3, 10);
		SpacerWidget above = new SpacerWidget(1, 0, 3, 10);
		SpacerWidget below = new SpacerWidget(1, 0, 3, 10);

		state.add(topEdge, null, 20);
		state.add(bottomEdge, null, 60);
		state.add(above, null, 19);
		state.add(below, null, 61);
		state.applyScrollPositions(0.0, 30, 60);

		assertTrue(topEdge.visible);
		assertTrue(bottomEdge.visible);
		assertFalse(above.visible);
		assertFalse(below.visible);
	}

	@Test
	void applyScrollPositionsPreservesDesiredHiddenAndInactiveState() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget hidden = new SpacerWidget(1, 0, 3, 10);
		SpacerWidget inactive = new SpacerWidget(1, 0, 3, 10);
		hidden.visible = false;
		hidden.active = true;
		inactive.visible = true;
		inactive.active = false;

		state.add(hidden, null, 40);
		state.add(inactive, null, 40);
		state.applyScrollPositions(0.0, 30, 60);

		assertFalse(hidden.visible);
		assertTrue(hidden.active);
		assertTrue(inactive.visible);
		assertFalse(inactive.active);
	}
}
