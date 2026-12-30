package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsResetActionsTest {
	@Test void holdButtonNamesItsResetUntilPressed() {
		SettingsResetHold hold = new SettingsResetHold();
		assertEquals("Hold 3s to Reset Settings", SettingsResetActions.holdLabel(true, hold, 0L));
		assertEquals("Hold 3s to Factory Reset", SettingsResetActions.holdLabel(false, hold, 0L));
	}

	@Test void holdButtonCountsDownWhilePressed() {
		SettingsResetHold hold = new SettingsResetHold();
		hold.start(1_000L);
		assertEquals("Keep holding 2.0s", SettingsResetActions.holdLabel(true, hold, 2_000L));
		assertFalse(hold.complete(3_999L));
		assertTrue(hold.complete(4_000L));
		assertEquals("Hold 3s to Factory Reset", SettingsResetActions.holdLabel(false, hold, 4_000L));
	}

	@Test void settingsResetReportsSettingsThatCouldNotBeSaved() {
		var saved = SettingsResetActions.settingsOutcome(true);
		assertTrue(saved.success());
		assertEquals("Settings reset to defaults. Saved data kept.", saved.message().getString());
		var failed = SettingsResetActions.settingsOutcome(false);
		assertFalse(failed.success());
		assertTrue(failed.message().getString().contains("could not be saved"));
	}

	@Test void settingsResetSaysWhatItKeeps() {
		assertTrue(SettingsResetActions.body(true).endsWith(SettingsResetDescription.PRESERVED));
		assertEquals("Reset All Settings", SettingsResetActions.title(true));
		assertEquals("Factory Reset wWaypoints", SettingsResetActions.title(false));
	}
}
