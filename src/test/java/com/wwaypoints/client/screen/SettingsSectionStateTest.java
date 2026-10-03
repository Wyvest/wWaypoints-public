package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsSectionStateTest {
	@Test
	void restoredCollapsedSectionStartsSettledAndCanExpand() {
		SettingsSectionState state = new SettingsSectionState(false);
		assertFalse(state.expanded());
		assertEquals(0.0F, state.reveal(1000, true));
		assertEquals(19, 200 - SettingsSectionState.removedHeight(200, state.reveal(1000, true)));
		state.toggle(1000, true);
		assertTrue(state.expanded());
		assertEquals(0.0F, state.reveal(1000, true));
		assertEquals(1.0F, state.reveal(1180, true));
	}

	@Test
	void sectionsStartExpandedAndCollapseToAUsableHeader() {
		SettingsSectionState state = new SettingsSectionState();
		assertTrue(state.expanded());
		assertEquals(1.0F, state.reveal(1000, true));
		state.toggle(1000, true);
		assertFalse(state.expanded());
		assertEquals(1.0F, state.reveal(1000, true));
		assertEquals(0.0F, state.reveal(1180, true));
		assertEquals(181, SettingsSectionState.removedHeight(200, state.reveal(1180, true)));
		assertEquals(0, SettingsSectionState.removedHeight(18, 0));
	}

	@Test
	void reversingMidFoldStartsAtTheCurrentVisibleHeight() {
		SettingsSectionState state = new SettingsSectionState();
		state.toggle(1000, true);
		float halfway = state.reveal(1090, true);
		assertTrue(halfway > 0 && halfway < 1);
		state.toggle(1090, true);
		assertEquals(halfway, state.reveal(1090, true), 0.0001F);
		assertTrue(state.reveal(1120, true) > halfway);
		assertEquals(1.0F, state.reveal(1270, true));
	}

	@Test
	void reducedAndNoMotionSnapBothDirections() {
		SettingsSectionState state = new SettingsSectionState();
		state.toggle(1000, false);
		assertEquals(0.0F, state.reveal(1000, false));
		state.toggle(1001, false);
		assertEquals(1.0F, state.reveal(1001, false));
	}

	@Test
	void disablingMotionSettlesAnInFlightTransition() {
		SettingsSectionState state = new SettingsSectionState();
		state.toggle(1000, true);
		assertEquals(0.0F, state.reveal(1010, false));
		assertEquals(0.0F, state.reveal(1020, true));
	}

	@Test
	void searchRevealsACollapsedSectionWithoutWaitingForAnimation() {
		SettingsSectionState state = new SettingsSectionState();
		state.toggle(1000, true);
		state.expand();
		assertTrue(state.expanded());
		assertEquals(1.0F, state.reveal(1010, true));
	}

	@Test
	void reflowRemovesOnlyBodySpaceAndPreservesGapsBetweenHeaders() {
		int fullFirst = 200, fullSecond = 100, gap = 10;
		int secondTop = fullFirst + gap - SettingsSectionState.removedHeight(fullFirst, 0);
		int thirdTop = fullFirst + gap + fullSecond + gap
			- SettingsSectionState.removedHeight(fullFirst, 0) - SettingsSectionState.removedHeight(fullSecond, 0);
		assertEquals(29, secondTop);
		assertEquals(58, thirdTop);
	}
}
