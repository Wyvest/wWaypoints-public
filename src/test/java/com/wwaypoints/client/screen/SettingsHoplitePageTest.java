package com.wwaypoints.client.screen;

import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsHoplitePageTest {
	@Test
	void partyWarpDefaultsOnForNewAndExistingConfigs() {
		assertTrue(new ModConfig().hopliteAllowPartyWarp);
		ModConfig existing = ConfigStorage.fromJson("{}");
		assertNotNull(existing);
		assertTrue(existing.hopliteAllowPartyWarp);
	}

	@Test
	void explicitDisabledWarpPermissionSurvivesConfigRoundTrip() {
		ModConfig config = new ModConfig();
		config.hopliteAllowPartyWarp = false;
		ModConfig restored = ConfigStorage.fromJson(ConfigStorage.toJson(config));
		assertNotNull(restored);
		assertFalse(restored.hopliteAllowPartyWarp);
	}

	@Test
	void newWaypointPartyPlacementDefaultsOnForNewAndExistingConfigs() {
		assertTrue(new ModConfig().hopliteNewWaypointsToParty);
		ModConfig existing = ConfigStorage.fromJson("{}");
		assertNotNull(existing);
		assertTrue(existing.hopliteNewWaypointsToParty);
		assertEquals(0xB15AE9, existing.hoplitePartyPersonalFolderColor);
	}

	@Test
	void personalPartyFolderColorRoundTripsThroughConfig() {
		ModConfig config = new ModConfig();
		config.hoplitePartyPersonalFolderColor = 0x123456;

		ModConfig restored = ConfigStorage.fromJson(ConfigStorage.toJson(config));

		assertNotNull(restored);
		assertEquals(0x123456, restored.hoplitePartyPersonalFolderColor);
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void masterSwitchPreservesDependentPreferencesThroughConfigRoundTrip(boolean partyManagement) {
		ModConfig config = new ModConfig();
		config.hopliteEnabled = true;
		config.hoplitePartyManagement = partyManagement;
		config.hopliteAutoSupplyDropWaypoints = false;
		config.hopliteAutoPickCreatesWaypoint = true;
		config.hopliteNewWaypointsToParty = true;
		config.hopliteAllowPartyWarp = false;

		SettingsHoplitePage.applyMasterToggle(config, false);

		assertFalse(config.hopliteEnabled);
		ModConfig restored = ConfigStorage.fromJson(ConfigStorage.toJson(config));
		assertNotNull(restored);
		assertFalse(restored.hopliteEnabled);
		assertDependentPreferences(restored, partyManagement);

		SettingsHoplitePage.applyMasterToggle(restored, true);

		assertTrue(restored.hopliteEnabled);
		assertDependentPreferences(restored, partyManagement);
	}

	private static void assertDependentPreferences(ModConfig config, boolean partyManagement) {
		assertEquals(partyManagement, config.hoplitePartyManagement);
		assertFalse(config.hopliteAutoSupplyDropWaypoints);
		assertTrue(config.hopliteAutoPickCreatesWaypoint);
		assertTrue(config.hopliteNewWaypointsToParty);
		assertFalse(config.hopliteAllowPartyWarp);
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
