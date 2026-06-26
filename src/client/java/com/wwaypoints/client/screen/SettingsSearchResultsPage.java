package com.wwaypoints.client.screen;

import net.minecraft.network.chat.Component;

final class SettingsSearchResultsPage {
	private SettingsSearchResultsPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		java.util.List<SettingsSearchResult> results = screen.currentSearchResults();
		int y = startY + 2;
		screen.searchState.clearJumpTargets();
		screen.searchState.clearActiveResultKeys();
		SettingsScreen.Page previousPage = screen.page;
		boolean previousSearchFilterMode = screen.searchFilterMode;
		SettingsScreen.Page previousSearchBuildPage = screen.searchBuildPage;
		boolean previousSearchBuildPageHeaderAdded = screen.searchBuildPageHeaderAdded;
		String previousPendingSearchSectionHeader = screen.pendingSearchSectionHeader;
		String previousCurrentSectionHeader = screen.currentSectionHeader;
		String normalizedQuery = SettingsSearchUtil.normalizeText(screen.searchState.query());
		SettingsSearchIndex.SearchResultPlan searchPlan = SettingsSearchIndex.resultPlan(results, normalizedQuery);

		screen.searchFilterMode = true;
		y = addSummary(screen, y, results.size(), normalizedQuery, btnH, rowGap);

		for (SettingsSearchResult result : searchPlan.actionResults()) {
			y = addActionResult(screen, y, result, btnH, rowGap);
		}
		screen.searchState.addActiveResultKeys(searchPlan.activeKeys());

		for (SettingsScreen.Page searchPage : searchPlan.pages()) {
			screen.page = searchPage;
			screen.searchBuildPage = searchPage;
			screen.searchBuildPageHeaderAdded = false;
			screen.pendingSearchSectionHeader = searchPage.label;
			screen.currentSectionHeader = searchPage.label;
			int before = screen.currentBuiltContentBottom(startY);
			SettingsPageRouter.buildRows(screen, y, btnH, rowGap);
			y = screen.currentBuiltContentBottom(startY);
			if (y > before) {
				y += 4;
			}
		}

		screen.searchFilterMode = previousSearchFilterMode;
		screen.searchBuildPage = previousSearchBuildPage;
		screen.searchBuildPageHeaderAdded = previousSearchBuildPageHeaderAdded;
		screen.pendingSearchSectionHeader = previousPendingSearchSectionHeader;
		screen.currentSectionHeader = previousCurrentSectionHeader;
		screen.page = previousPage;
		screen.searchState.clearActiveResultKeys();
		if (results.isEmpty()) {
			screen.searchRowTextAllowed = true;
			SettingsContentRows.addRowText(screen, y, "No matches", "Try a narrower or different query.", screen.panelLeft() + 20, screen.panelWidth() - 40, btnH);
			screen.searchRowTextAllowed = false;
		}
	}

	static int addSummary(SettingsScreen screen, int y, int resultCount, String normalizedQuery, int rowH, int rowGap) {
		String label = resultCount == 1 ? "1 search result" : resultCount + " search results";
		String description = normalizedQuery != null && !normalizedQuery.isBlank()
			? "Best matches for \"" + normalizedQuery + "\". Menu results open the right settings screen; direct results can be edited here."
			: "Type to search settings, nested menus, and Waypoint Preset options.";
		screen.setSearchPageAndSection(SettingsScreen.Page.GENERAL, "Search");
		screen.setSearchRowTextAllowed(true);
		int extra = SettingsContentRows.addRowText(screen, y, label, description, screen.panelLeft() + 20, Math.max(1, screen.panelWidth() - 40), rowH);
		screen.setSearchRowTextAllowed(false);
		return y + rowH + extra + rowGap + screen.searchResultExtraGap();
	}

	static int addActionResult(SettingsScreen screen, int y, SettingsSearchResult result, int rowH, int rowGap) {
		SettingsSearchEntry entry = result != null ? result.entry() : null;
		if (entry == null) {
			return y;
		}
		int pad = 20;
		int innerX = screen.panelLeft() + pad;
		int innerW = Math.max(1, screen.panelWidth() - pad * 2);
		String buttonText = actionButtonLabel(entry.action());
		int buttonW = Math.max(96, Math.min(150, (screen.screenFont() != null ? screen.screenFont().width(buttonText) : 60) + 34));
		int gap = 18;
		int labelW = Math.max(120, innerW - buttonW - gap);
		int buttonX = innerX + labelW + gap;
		screen.setSearchPageAndSection(entry.page(), entry.section());
		screen.setSearchRowTextAllowed(true);
		String description = entry.description();
		int extra = SettingsContentRows.addRowText(screen, y, entry.label(), description, innerX, labelW, rowH, () -> SettingsSearchCoordinator.openResult(screen, entry));
		screen.setSearchRowTextAllowed(false);
		int rowHeight = rowH + extra;
		UiButton open = new UiButton(buttonX, y + Math.max(0, (rowHeight - rowH) / 2), buttonW, rowH, Component.literal(buttonText), () -> SettingsSearchCoordinator.openResult(screen, entry));
		screen.addSettingsWidget(open);
		screen.addRowActionTarget(new RowActionTarget(screen.resultCardX(), y - 6, screen.resultCardW(), rowHeight + 10, () -> SettingsSearchCoordinator.openResult(screen, entry)));
		return y + rowHeight + rowGap + screen.searchResultExtraGap();
	}

	static String actionButtonLabel(SettingsSearchAction action) {
		return action == SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS ? "Open Options" : "Open Menu";
	}
}







