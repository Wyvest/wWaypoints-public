package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FolderNavigationKeybindServiceTest {
	@Test
	void releasingTheModifierDoesNotTurnAHeldKeyIntoAPress() {
		assertFalse(press(false, false));
		assertFalse(press(true, true));
		assertFalse(press(true, false), "the same press must stay ineligible after Ctrl is released");
		assertFalse(press(false, false));
		assertTrue(press(true, false));
		assertFalse(press(true, false), "a held key toggles once");
		press(false, false);
	}

	private static boolean press(boolean down, boolean modifier) {
		return FolderNavigationKeybindService.freshPress("folder", down, () -> modifier);
	}
}
