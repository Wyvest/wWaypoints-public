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
		y = addSummary(screen, y, searchPlan.visibleCount(), normalizedQuery, btnH, rowGap);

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
			int after = screen.currentBuiltContentBottom(startY);
			y = after;
			if (after > before) {
				y += rowGap + screen.searchResultExtraGap();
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
			String description = normalizedQuery != null && !normalizedQuery.isBlank()
				? "No settings match \"" + normalizedQuery + "\""
				: "Type a setting name or action.";
			screen.rowTexts.add(new RowText(y + 14, "No results found", description, null, 0, screen.panelLeft() + 20, screen.panelWidth() - 40, 0xFFEAEAEA, 0xFFBFC7D0, null));
		}
	}

	static int addSummary(SettingsScreen screen, int y, int resultCount, String normalizedQuery, int rowH, int rowGap) {
		String label = "Search Results";
		String description = normalizedQuery != null && !normalizedQuery.isBlank()
			? (resultCount == 1 ? "1 result" : resultCount + " results") + " for \"" + normalizedQuery + "\""
			: "Type to search settings, nested menus, and Waypoint Preset options.";
		int x = screen.panelLeft() + 20;
		int w = Math.max(1, screen.panelWidth() - 40);
		screen.rowTexts.add(new RowText(y, label, description, null, 0, x, w, 0xFFEAEAEA, 0xFFBFC7D0, null));
		if (normalizedQuery != null && !normalizedQuery.isBlank()) {
			addActiveSearchTopControls(screen, rowH);
		}
		return y + rowH + 18 + rowGap + 10;
	}

	private static void addActiveSearchTopControls(SettingsScreen screen, int rowH) {
		int clearW = 86;
		int scopeW = 194;
		int gap = 10;
		int controlH = Math.min(18, rowH);
		int topY = screen.panelTop;
		int maxRight = screen.panelRight() - 112;
		int clearX = maxRight - clearW;
		int scopeX = clearX - gap - scopeW;
		UiDropdown<SettingsSearchScope> scope = new UiDropdown<>(
			scopeX,
			topY,
			scopeW,
			controlH,
			SettingsSearchScope.valuesList(),
			screen.searchState.scope(),
			value -> "Search in: " + (value != null ? value.label() : SettingsSearchScope.ALL.label()),
			value -> {
				screen.searchState.setScope(value);
				screen.contentScroll = 0;
				screen.init();
			}
		);
		screen.addSettingsWidget(scope);
		screen.fixedWidgets.add(scope);

		UiButton clear = new UiButton(clearX, topY, clearW, controlH, Component.literal("Clear"), () -> {
			screen.searchState.clear();
			screen.contentScroll = 0;
			screen.init();
		});
		screen.addSettingsWidget(clear);
		screen.fixedWidgets.add(clear);
	}

	static int addActionResult(SettingsScreen screen, int y, SettingsSearchResult result, int rowH, int rowGap) {
		SettingsSearchEntry entry = result != null ? result.entry() : null;
		if (entry == null) {
			return y;
		}
		int innerX = screen.resultCardX() + 18;
		int innerW = Math.max(1, screen.resultCardW() - 36);
		String buttonText = actionButtonLabel(entry);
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
		UiButton open = new UiButton(buttonX, y - SettingsRowTextRenderer.searchCardTopInset() + Math.max(0, (rowHeight - rowH) / 2), buttonW, rowH, Component.literal(buttonText), () -> SettingsSearchCoordinator.openResult(screen, entry));
		screen.addSettingsWidget(open);
		screen.addRowActionTarget(new RowActionTarget(screen.resultCardX(), y - 9, screen.resultCardW(), rowHeight, () -> SettingsSearchCoordinator.openResult(screen, entry)));
		return y + rowHeight + rowGap + screen.searchResultExtraGap();
	}

	static String actionButtonLabel(SettingsSearchEntry entry) {
		SettingsSearchAction action = entry != null ? entry.action() : null;
		if (action == SettingsSearchAction.OPEN_LABEL_STYLIST) {
			return "Open Waypoint Presets";
		}
		if (action == SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS) {
			return "Open Options";
		}
		if (action == SettingsSearchAction.OPEN_PAGE && entry != null && entry.page() == SettingsScreen.Page.KEYBINDS) {
			return "Open Controls";
		}
		return action == SettingsSearchAction.OPEN_PAGE ? "Open Page" : "Open Menu";
	}
}

