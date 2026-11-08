package com.wwaypoints.client.screen;

import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashSet;

final class SettingsSearchCoordinator {
	private SettingsSearchCoordinator() {
	}

	static boolean matchesRow(SettingsScreen screen, String label, String description) {
		return screen.searchState.matchesRow(
			screen.searchFilterMode,
			screen.searchBuildPage,
			screen.currentSectionHeader,
			label,
			description
		);
	}

	static int flushHeaders(SettingsScreen screen, int y) {
		if (screen.searchFilterMode && screen.searchBuildPage != null) {
			screen.searchBuildPageHeaderAdded = true;
			screen.pendingSearchSectionHeader = null;
			return y;
		}
		return y;
	}

	static String currentMetaLine(SettingsScreen screen) {
		return SettingsSearchIndex.metaLine(screen.searchFilterMode, screen.page, screen.currentSectionHeader);
	}

	static int metaLineHeight(SettingsScreen screen, String meta, int width) {
		return SettingsSearchIndex.metaLineHeight(screen.screenFont(), meta, width);
	}

	static int titleOffset(SettingsScreen screen, String meta, int width) {
		return SettingsSearchIndex.titleOffset(screen.screenFont(), meta, width);
	}

	static void addJumpTarget(SettingsScreen screen, String meta, String label, int x, int y, int width, int rowH) {
		int targetY = y + titleOffset(screen, meta, width);
		screen.searchState.addJumpTarget(screen.page, screen.currentSectionHeader, label, x, targetY, width, screen.screenFont(), rowH);
	}

	static int resultExtraGap(SettingsScreen screen) {
		return SettingsSearchIndex.resultExtraGap(screen.searchFilterMode);
	}

	static int resultCardX(SettingsScreen screen) {
		return screen.panelLeft() + 20;
	}

	static int resultCardW(SettingsScreen screen) {
		return Math.max(1, screen.panelRight() - screen.panelLeft() - 40);
	}

	static boolean matchesJumpHighlight(SettingsScreen screen, String label) {
		return SettingsSearchIndex.matchesJumpHighlight(
			screen.jumpHighlightUntilMs,
			screen.page,
			screen.currentSectionHeader,
			label,
			screen.jumpHighlightPage,
			screen.jumpHighlightSection,
			screen.jumpHighlightLabel
		);
	}

	static void onQueryChanged(SettingsScreen screen, String query) {
		SettingsSearchState.QueryChange change = screen.searchState.updateQuery(query, screen.contentScroll);
		if (change.changed()) {
			boolean wasFocused = screen.settingsSearchBox != null && screen.settingsSearchBox.isFocused();
			screen.contentScroll = change.contentScrollAfter();
			screen.init();
			if (wasFocused && screen.settingsSearchBox != null) {
				screen.settingsSearchBox.setFocused(true);
				screen.settingsSearchBox.setCursorPosition(screen.settingsSearchBox.getValue().length());
				screen.settingsSearchBox.setHighlightPos(screen.settingsSearchBox.getCursorPosition());
			}
		}
	}

	static List<SettingsSearchEntry> buildIndexSnapshot(SettingsScreen screen, int startY, int btnH, int rowGap) {
		SettingsScreen.Page previousPage = screen.page;
		boolean previousIndexingMode = screen.searchIndexingMode;
		SettingsScreen.Page previousIndexPage = screen.searchIndexPage;
		String previousIndexSection = screen.searchIndexSection;
		screen.searchIndexingMode = true;

		for (SettingsScreen.Page page : searchablePages()) {
			screen.page = page;
			screen.searchIndexPage = page;
			screen.searchIndexSection = page.label;
			screen.currentSectionHeader = page.label;
			SettingsPageRouter.buildRows(screen, startY, btnH, rowGap);
		}

		screen.searchState.addSyntheticEntries();
		List<SettingsSearchEntry> snapshot = List.copyOf(screen.searchState.entries());
		screen.searchState.clearEntries();
		screen.searchIndexingMode = previousIndexingMode;
		screen.searchIndexPage = previousIndexPage;
		screen.searchIndexSection = previousIndexSection;
		screen.page = previousPage;
		screen.clearSearchIndexBuildArtifacts();
		return snapshot;
	}

	static List<SettingsScreen.Page> searchablePages() {
		LinkedHashSet<SettingsScreen.Page> pages = new LinkedHashSet<>();
		for (SettingsSidebarEntry entry : SettingsNavigationModel.sidebarEntries()) {
			if (entry != null && entry.page != null) {
				pages.add(entry.page);
				for (SettingsTabDef tab : SettingsNavigationModel.tabsFor(entry.page)) {
					if (tab != null && tab.target() != null) {
						pages.add(tab.target());
					}
				}
			}
		}
		// Preset properties belong to individual editors, not the settings search.
		pages.remove(SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST);
		return new ArrayList<>(pages);
	}

	static void openResult(SettingsScreen screen, SettingsSearchEntry entry) {
		if (entry != null && entry.page() != null) {
			if (entry.page() == SettingsScreen.Page.HOPLITE_EXTRAS
				&& SettingsToggleSneakSection.isAdvancedResult(entry.section(), entry.label())) {
				screen.toggleSneakDisclosure.reveal();
			}
			if (entry.page() == SettingsScreen.Page.IMPORT) {
				screen.importSubTab = importSubTabForSection(entry.section());
			}
			if (entry.action() == SettingsSearchAction.OPEN_IMPORT_EXPORT) {
				clearAndOpenPage(screen, SettingsScreen.Page.IMPORT);
			} else if (entry.action() == SettingsSearchAction.OPEN_PAGE && !"Cycle Options".equals(entry.label())) {
				clearAndOpenPage(screen, entry.page());
			} else {
				screen.page = entry.page();
				screen.jumpHighlightPage = entry.page();
				screen.jumpHighlightSection = entry.section();
				screen.jumpHighlightLabel = entry.label();
				screen.jumpHighlightUntilMs = System.currentTimeMillis() + 1000L;
				screen.searchState.clear();
				screen.contentScroll = 0;
				screen.init();
			}
		}
	}

	static int importSubTabForSection(String section) {
		return 0;
	}

	static void clearState(SettingsScreen screen) {
		screen.searchState.clear();
	}

	static void openToggleSneakOptions(SettingsScreen screen) {
		clearState(screen);
		screen.contentScroll = 0;
		screen.page = SettingsScreen.Page.HOPLITE_EXTRAS;
		screen.jumpHighlightPage = screen.page;
		screen.jumpHighlightSection = "Toggle Sneak";
		screen.jumpHighlightLabel = "Toggle Sneak Keybind";
		screen.jumpHighlightUntilMs = System.currentTimeMillis() + 1000L;
		screen.init();
	}

	static void clearAndOpenPage(SettingsScreen screen, SettingsScreen.Page targetPage) {
		if (targetPage != null) {
			clearState(screen);
			screen.contentScroll = 0;
			if (targetPage == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
				screen.forceComposerStylist = false;
			}
			SettingsExtensions.clearActive(screen);
			screen.page = targetPage;
			String primarySig = SettingsNavigationModel.stripSignature(screen.tabStripRows);
			String secondarySig = SettingsNavigationModel.stripSignature(screen.secondaryTabStripRows);
			screen.init();
			if (!primarySig.equals(SettingsNavigationModel.stripSignature(screen.tabStripRows))) {
				screen.primaryTabIndicator.reset();
			}

			if (!secondarySig.equals(SettingsNavigationModel.stripSignature(screen.secondaryTabStripRows))) {
				screen.secondaryTabIndicator.reset();
			}
		}
	}
}







