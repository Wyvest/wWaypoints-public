package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsSearchUtilTest {
	@Test
	void normalizeQueryTrimsAndLowercasesOnly() {
		assertEquals("label style", SettingsSearchUtil.normalizeQuery("  LaBeL Style  "));
		assertEquals("", SettingsSearchUtil.normalizeQuery(null));
	}

	@Test
	void normalizeTextCollapsesPunctuationIntoWordSpaces() {
		assertEquals("label fade 100", SettingsSearchUtil.normalizeText("Label-Fade: 100%"));
		assertEquals("abc 123", SettingsSearchUtil.normalizeText("  ABC___123  "));
		assertEquals("", SettingsSearchUtil.normalizeText(" -- "));
	}

	@Test
	void settingKeyCombinesPageSectionAndLabel() {
		assertEquals("general rendering show distance", SettingsSearchUtil.settingKey("General", "Rendering", "Show Distance"));
		assertEquals("show distance", SettingsSearchUtil.settingKey(null, null, "Show Distance"));
	}

	@Test
	void inferredKeywordsAddSearchAliasesForCommonUserTerms() {
		String transfer = SettingsSearchUtil.inferredKeywords("Import", "Waypoints", "Load Waypoints", "Open from .wwaypoint file and clipboard");
		assertTrue(transfer.contains("receive"));
		assertTrue(transfer.contains("restore"));
		assertTrue(transfer.contains("paste"));
		assertTrue(transfer.contains("browse"));
		assertTrue(transfer.contains("marker"));

		String presets = SettingsSearchUtil.inferredKeywords("Templates", "Preset Library", "Save Template", "Reusable label color keybind shortcut");
		assertTrue(presets.contains("library"));
		assertTrue(presets.contains("collection"));
		assertTrue(presets.contains("hue"));
		assertTrue(presets.contains("rebind"));
	}

	@Test
	void scoreRanksExactLabelAndRequiresEveryToken() {
		String query = SettingsSearchUtil.normalizeText("Show Distance");
		String[] tokens = query.split("\\s+");

		int exact = SettingsSearchUtil.score("Show Distance", "", "Rendering", "General", "", true, 0, query, tokens);
		int partial = SettingsSearchUtil.score("Distance", "Show compact distance", "Rendering", "General", "", true, 1, query, tokens);
		int missingToken = SettingsSearchUtil.score("Show Label", "", "Rendering", "General", "", true, 0, query, tokens);

		assertTrue(exact > partial);
		assertEquals(Integer.MIN_VALUE, missingToken);
	}

	@Test
	void scoreBoostsNonJumpActionsAndKeywordMatches() {
		String query = SettingsSearchUtil.normalizeText("import");
		String[] tokens = query.split("\\s+");

		int jump = SettingsSearchUtil.score("Import", "", "Files", "Settings", "", true, 0, query, tokens);
		int action = SettingsSearchUtil.score("Import", "", "Files", "Settings", "", false, 0, query, tokens);
		int keyword = SettingsSearchUtil.score("Files", "", "Advanced", "Settings", "import export", true, 0, query, tokens);

		assertTrue(action > jump);
		assertTrue(keyword > Integer.MIN_VALUE);
	}
}
