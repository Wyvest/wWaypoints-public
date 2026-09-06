package com.wwaypoints.client.screen;

import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsHoplitePageTest {
	@Test
	void newWaypointPartyPlacementDefaultsOnForNewAndExistingConfigs() {
		assertTrue(new ModConfig().hopliteNewWaypointsToParty);
		ModConfig existing = ConfigStorage.fromJson("{}");
		assertNotNull(existing);
		assertTrue(existing.hopliteNewWaypointsToParty);
	}

	@Test
	void disablingMasterSwitchAlsoDisablesPartyManagement() {
		ModConfig config = new ModConfig();
		config.hopliteEnabled = true;
		config.hoplitePartyManagement = true;

		SettingsHoplitePage.applyMasterToggle(config, false);

		assertFalse(config.hopliteEnabled);
		assertFalse(config.hoplitePartyManagement);
	}

	@Test
	void enablingMasterSwitchDoesNotOverridePartyPreference() {
		ModConfig config = new ModConfig();
		config.hopliteEnabled = false;
		config.hoplitePartyManagement = false;

		SettingsHoplitePage.applyMasterToggle(config, true);

		assertTrue(config.hopliteEnabled);
		assertFalse(config.hoplitePartyManagement);
	}
}
