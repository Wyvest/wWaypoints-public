package com.wwaypoints.client.screen;

import java.util.List;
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

	@Test
	void deathRelatedQueriesPreferDeathWaypointSetting() {
		List<SettingsSearchEntry> entries = List.of(
			productionEntry(SettingsScreen.Page.GENERAL, "Menus & Utility", "Open waypoint menu", "Opens the waypoint list/menu.", 0),
			productionEntry(SettingsScreen.Page.GENERAL, "General", "Death waypoints", "Create a temporary waypoint at your death location.", 1)
		);

		for (String query : List.of("die", "dead", "killed", "loot")) {
			String normalizedQuery = SettingsSearchUtil.normalizeText(query);
			String winningLabel = topMatchLabel(entries, normalizedQuery);
			assertEquals("Death waypoints", winningLabel, "Query '" + query + "' should favor Death waypoints");
		}
	}

	@Test
	void waypointListAndSortOrderQueriesMatchExpectedRows() {
		List<SettingsSearchEntry> entries = List.of(
			productionEntry(SettingsScreen.Page.GENERAL, "General", "Sort order", "Applies on new waypoints and when opening the Waypoints menu.", 0),
			productionEntry(SettingsScreen.Page.KEYBINDS, "Menus & Utility", "Open waypoint menu", "Opens the waypoint list/menu.", 1)
		);

		assertEquals("Sort order", topMatchLabel(entries, SettingsSearchUtil.normalizeText("list order")),
			"List/order phrasing should prefer Sort order.");
		assertEquals("Open waypoint menu", topMatchLabel(entries, SettingsSearchUtil.normalizeText("open waypoint menu")),
			"Waypoint menu query should prefer Open waypoint menu.");
	}

	@Test
	void uiScaleQueriesPreferUiScaleSetting() {
		List<SettingsSearchEntry> entries = List.of(
			productionEntry(SettingsScreen.Page.GENERAL, "UI", "UI Scale", "Menu size. The middle option adapts for lower resolutions.", 0),
			productionEntry(SettingsScreen.Page.GENERAL, "UI", "Menu background darkness", "How dark the backdrop around menus is.", 1)
		);

		for (String query : List.of("small", "medium", "big")) {
			assertEquals(
				"UI Scale",
				topMatchLabel(entries, SettingsSearchUtil.normalizeText(query)),
				"Query '" + query + "' should hit UI Scale."
			);
		}
	}

	@Test
	void reducedMotionQueriesPreferAnimationsSetting() {
		List<SettingsSearchEntry> entries = List.of(
			productionEntry(SettingsScreen.Page.GENERAL, "UI", "Animations", "All enables full UI motion. Reduced stays non-disruptive and avoids motion that slows you down. None snaps UI changes.", 0),
			productionEntry(SettingsScreen.Page.GENERAL, "UI", "Menu background darkness", "How dark the backdrop around menus is.", 1)
		);

		for (String query : List.of("less animations", "no motion")) {
			assertEquals(
				"Animations",
				topMatchLabel(entries, SettingsSearchUtil.normalizeText(query)),
				"Motion-reduction style query should prefer Animations."
			);
		}
	}

	@Test
	void fillerWordsDoNotBlockIntentQueries() {
		List<SettingsSearchEntry> entries = List.of(
			productionEntry(SettingsScreen.Page.GENERAL, "General", "Sort order", "Applies on new waypoints and when opening the Waypoints menu.", 0),
			productionEntry(SettingsScreen.Page.GENERAL, "UI", "UI Scale", "Menu size. The middle option adapts for lower resolutions.", 1),
			productionEntry(SettingsScreen.Page.GENERAL, "UI", "Animations", "All enables full UI motion. Reduced stays non-disruptive and avoids motion that slows you down. None snaps UI changes.", 2),
			productionEntry(SettingsScreen.Page.HOPLITE_EXTRAS, "Extras", "Disable Sign GUI popup", "When ON, placing signs will not open the sign editor. A server can turn this feature off.", 3)
		);

		assertEquals("UI Scale", topMatchLabel(entries, SettingsSearchUtil.normalizeText("make menu smaller")));
		assertEquals("Sort order", topMatchLabel(entries, SettingsSearchUtil.normalizeText("change list order")));
		assertEquals("Animations", topMatchLabel(entries, SettingsSearchUtil.normalizeText("turn off animations")));
		assertEquals("Disable Sign GUI popup", topMatchLabel(entries, SettingsSearchUtil.normalizeText("how do I stop signs popping up")));
	}

	@Test
	void signPopupAndToggleMetadataPreferSignGuiPopupAndToggleSneak() {
		List<SettingsSearchEntry> entries = List.of(
			productionEntry(SettingsScreen.Page.KEYBINDS, "Menus & Utility", "Disable Sign GUI popup", "Toggles suppressing the Sign GUI popup on or off.", 0),
			productionEntry(SettingsScreen.Page.HOPLITE_EXTRAS, "Extras", "Disable Sign GUI popup", "When ON, placing signs will not open the sign editor. A server can turn this feature off.", 1),
			productionEntry(SettingsScreen.Page.KEYBINDS, "Extras", "Toggle Sneak", "Toggles sneak on or off.", 2, SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS)
		);

		assertEquals("Disable Sign GUI popup", topMatchLabel(entries, SettingsSearchUtil.normalizeText("sign")),
			"Search for sign should prefer Disable Sign GUI popup metadata.");
		assertTrue(matches(entries.get(0), SettingsSearchUtil.normalizeText("sign")),
			"Search for sign should match the keybind row.");
		assertTrue(matches(entries.get(1), SettingsSearchUtil.normalizeText("sign")),
			"Search for sign should match the Extras toggle row.");
		assertEquals("Toggle Sneak", topMatchLabel(entries, SettingsSearchUtil.normalizeText("shift")),
			"Search for shift should prefer Toggle Sneak.");
		assertEquals("Toggle Sneak", topMatchLabel(entries, SettingsSearchUtil.normalizeText("crouch")),
			"Search for crouch should prefer Toggle Sneak.");
	}

	@Test
	void importExportShareRestoreQueriesPreferCorrectActionCards() {
		SettingsSearchState searchState = new SettingsSearchState();
		searchState.addSyntheticEntries();
		List<SettingsSearchEntry> entries = searchState.entries();

		assertEquals(
			"Save or Send Waypoints",
			topMatchLabel(entries, SettingsSearchUtil.normalizeText("backup share send")),
			"Backup/share/send query should prefer Save/Send waypoints import export action."
		);
		assertEquals(
			"Receive or Load Waypoints",
			topMatchLabel(entries, SettingsSearchUtil.normalizeText("restore load paste")),
			"Restore/load/paste query should prefer Receive/Load waypoints import export action."
		);
	}

	@Test
	void searchablePagesIncludeTabbedSettings() {
		List<SettingsScreen.Page> pages = SettingsSearchCoordinator.searchablePages();
		assertTrue(pages.contains(SettingsScreen.Page.HOPLITE_EXTRAS));
		assertTrue(pages.contains(SettingsScreen.Page.TEMPLATES));
	}

	@Test
	void searchMetaUsesNavigationContextForTabbedPages() {
		assertEquals("Hoplite", SettingsSearchIndex.metaLine(true, SettingsScreen.Page.HOPLITE, "Hoplite"));
		assertEquals("Controls / Extras", SettingsSearchIndex.metaLine(true, SettingsScreen.Page.KEYBINDS, "Extras"));
		assertEquals("Integrations / Extras", SettingsSearchIndex.metaLine(true, SettingsScreen.Page.HOPLITE_EXTRAS, "Extras"));
		assertEquals("Data / Waypoints", SettingsSearchIndex.metaLine(true, SettingsScreen.Page.IMPORT, "Waypoints"));
	}

	@Test
	void waypointPresetActionResultsCollapseToOneOpenPresetCard() {
		List<SettingsSearchResult> results = List.of(
			new SettingsSearchResult(
				productionEntry(SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST, "Shape", "Colored Fill", "Use the waypoint color for this element's fill.", 0, SettingsSearchAction.OPEN_LABEL_STYLIST),
				100
			),
			new SettingsSearchResult(
				productionEntry(SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST, "Shape", "Colored Outline", "Use the waypoint color for this element's outline.", 1, SettingsSearchAction.OPEN_LABEL_STYLIST),
				95
			),
			new SettingsSearchResult(
				productionEntry(SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST, "Text", "Default Text", "Text shown by the global text layer.", 2, SettingsSearchAction.OPEN_LABEL_STYLIST),
				90
			)
		);

		SettingsSearchIndex.SearchResultPlan plan = SettingsSearchIndex.resultPlan(results, "colored");

		assertEquals(1, plan.actionResults().size());
		assertEquals("Open Waypoint Presets", plan.actionResults().get(0).entry().label());
		assertEquals(SettingsSearchAction.OPEN_LABEL_STYLIST, plan.actionResults().get(0).entry().action());
	}

	@Test
	void searchResultsRespectSidebarScope() {
		List<SettingsSearchEntry> entries = List.of(
			productionEntry(SettingsScreen.Page.GENERAL, "General", "Death waypoints", "Create a temporary waypoint at your death location.", 0),
			productionEntry(SettingsScreen.Page.KEYBINDS, "Extras", "Toggle Sneak Keybind", "Open Toggle Sneak options.", 1, SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS),
			productionEntry(SettingsScreen.Page.HOPLITE_EXTRAS, "Extras", "Show hidden potion effects (HUD)", "When ON, effects with hideParticles=true still show on the HUD.", 2),
			productionEntry(SettingsScreen.Page.IMPORT, "Waypoints", "Export waypoints", "Save waypoint data to a file.", 3),
			productionEntry(SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST, "Shape", "Colored Fill", "Use the waypoint color for this element's fill.", 4, SettingsSearchAction.OPEN_LABEL_STYLIST)
		);

		assertEquals(
			List.of("Death waypoints"),
			SettingsSearchIndex.results(entries, "de", SettingsSearchScope.GENERAL).stream().map(r -> r.entry().label()).toList()
		);
		assertEquals(
			List.of("Show hidden potion effects (HUD)"),
			SettingsSearchIndex.results(entries, "show", SettingsSearchScope.INTEGRATIONS).stream().map(r -> r.entry().label()).toList()
		);
		assertEquals(
			List.of("Colored Fill"),
			SettingsSearchIndex.results(entries, "color", SettingsSearchScope.WAYPOINT_PRESETS).stream().map(r -> r.entry().label()).toList()
		);
	}

	@Test
	void cycleOptionsSearchResultIsRedirectAction() {
		java.util.ArrayList<SettingsSearchEntry> entries = new java.util.ArrayList<>();
		SettingsSearchIndex.recordEntry(
			entries,
			SettingsScreen.Page.KEYBINDS,
			"Hide Waypoints",
			"Cycle Options",
			"Press the keybind to cycle through these options from left to right."
		);

		List<SettingsSearchResult> results = SettingsSearchIndex.results(entries, "cycle options", SettingsSearchScope.ALL);
		SettingsSearchIndex.SearchResultPlan plan = SettingsSearchIndex.resultPlan(results, "cycle options");

		assertEquals(1, plan.actionResults().size());
		assertEquals(0, plan.activeKeys().size());
		assertEquals("Open Controls", plan.actionResults().get(0).entry().label());
		assertEquals(SettingsSearchAction.OPEN_PAGE, plan.actionResults().get(0).entry().action());
	}

	private static SettingsSearchEntry productionEntry(
		SettingsScreen.Page page,
		String section,
		String label,
		String description,
		int ordinal
	) {
		return productionEntry(page, section, label, description, ordinal, SettingsSearchAction.JUMP);
	}

	private static SettingsSearchEntry productionEntry(
		SettingsScreen.Page page,
		String section,
		String label,
		String description,
		int ordinal,
		SettingsSearchAction action
	) {
		return new SettingsSearchEntry(
			page,
			section,
			label,
			description,
			ordinal,
			action,
			SettingsSearchUtil.inferredKeywords(page != null ? page.label : "", section, label, description)
		);
	}

	private static String topMatchLabel(List<SettingsSearchEntry> entries, String normalizedQuery) {
		String[] tokens = normalizedQuery.isEmpty() ? new String[0] : normalizedQuery.split("\\s+");
		SettingsSearchEntry top = null;
		int topScore = Integer.MIN_VALUE;
		for (SettingsSearchEntry entry : entries) {
			int score = SettingsSearchIndex.score(entry, normalizedQuery, tokens);
			if (score > topScore) {
				topScore = score;
				top = entry;
			}
		}
		return top == null ? "" : top.label();
	}

	private static boolean matches(SettingsSearchEntry entry, String normalizedQuery) {
		String[] tokens = normalizedQuery.isEmpty() ? new String[0] : normalizedQuery.split("\\s+");
		return SettingsSearchIndex.score(entry, normalizedQuery, tokens) > Integer.MIN_VALUE;
	}
}
