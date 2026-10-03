package com.wwaypoints.client;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsSectionPreferencesConfigTest {
	@Test
	void defaultsAndLegacyConfigsStartWithEverySectionExpanded() {
		assertTrue(new ModConfig().collapsedSettingsSections.isEmpty());
		assertTrue(ConfigStorage.fromJson("{}").collapsedSettingsSections.isEmpty());
		assertTrue(ConfigStorage.fromJson("{\"collapsedSettingsSections\":null}").collapsedSettingsSections.isEmpty());
	}

	@Test
	void collapsedSectionsRoundTripAndExpandedSectionsStayAbsent() {
		ModConfig cfg = new ModConfig();
		cfg.collapsedSettingsSections.addAll(Set.of("GENERAL:General:1", "GENERAL:UI:1", "KEYBINDS:Hide Waypoints:1"));
		ModConfig restored = ConfigStorage.fromJson(ConfigStorage.toJson(cfg));
		assertEquals(cfg.collapsedSettingsSections, restored.collapsedSettingsSections);
		restored.collapsedSettingsSections.remove("GENERAL:UI:1");
		ModConfig restarted = ConfigStorage.fromJson(ConfigStorage.toJson(restored));
		assertEquals(Set.of("GENERAL:General:1", "KEYBINDS:Hide Waypoints:1"), restarted.collapsedSettingsSections);
	}

	@Test
	void settingsImportPreservesValidKeysAndRepairsInvalidEntries() {
		ModConfig cfg = ConfigStorage.fromJson("{\"config\":{\"collapsedSettingsSections\":[null,\"\",\"  \",\"GENERAL:UI:1\",\"GENERAL:UI:1\"]}}");
		assertEquals(Set.of("GENERAL:UI:1"), cfg.collapsedSettingsSections);
	}
}
