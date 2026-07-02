package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.client.gui.Font;

final class SettingsSearchState {
	private final List<SettingsSearchEntry> entries = new ArrayList<>();
	private final List<SettingsSearchJumpTarget> jumpTargets = new ArrayList<>();
	private final LinkedHashSet<String> activeResultKeys = new LinkedHashSet<>();
	private String query = "";
	private SettingsSearchScope scope = SettingsSearchScope.ALL;
	private int savedContentScrollBeforeSearch;
	private List<SettingsSearchResult> cachedResults = List.of();

	boolean isActive() {
		return SettingsSearchIndex.isActive(query);
	}

	String query() {
		return query;
	}

	SettingsSearchScope scope() {
		return scope;
	}

	void setScope(SettingsSearchScope scope) {
		SettingsSearchScope next = scope != null ? scope : SettingsSearchScope.ALL;
		if (this.scope != next) {
			this.scope = next;
			this.cachedResults = List.of();
			this.jumpTargets.clear();
			this.activeResultKeys.clear();
		}
	}

	QueryChange updateQuery(String nextQuery, int contentScroll) {
		String next = nextQuery != null ? nextQuery : "";
		if (next.equals(query)) {
			return new QueryChange(false, contentScroll);
		}
		boolean wasActive = isActive();
		query = next;
		boolean nowActive = isActive();
		int nextScroll = contentScroll;
		if (!wasActive && nowActive) {
			savedContentScrollBeforeSearch = contentScroll;
			nextScroll = 0;
		} else if (wasActive && nowActive) {
			nextScroll = 0;
		} else if (wasActive) {
			nextScroll = savedContentScrollBeforeSearch;
		}
		return new QueryChange(true, nextScroll);
	}

	void clear() {
		query = "";
		jumpTargets.clear();
		activeResultKeys.clear();
		cachedResults = List.of();
	}

	void resetForInit() {
		entries.clear();
		jumpTargets.clear();
		activeResultKeys.clear();
	}

	List<SettingsSearchEntry> entries() {
		return entries;
	}

	void clearEntries() {
		entries.clear();
	}

	void addSyntheticEntries() {
		SettingsSearchIndex.addSyntheticEntries(entries);
	}

	void recordEntry(SettingsScreen.Page page, String section, String label, String description) {
		SettingsSearchIndex.recordEntry(entries, page, section, label, description);
	}

	List<SettingsSearchResult> currentResults() {
		cachedResults = SettingsSearchIndex.results(entries, query, scope);
		return cachedResults;
	}

	List<SettingsSearchResult> cachedResults() {
		return cachedResults;
	}

	boolean matchesRow(
		boolean searchFilterMode,
		SettingsScreen.Page buildPage,
		String currentSection,
		String label,
		String description
	) {
		return SettingsSearchIndex.matchesRow(searchFilterMode, query, activeResultKeys, buildPage, currentSection, label, description);
	}

	void clearJumpTargets() {
		jumpTargets.clear();
	}

	void addJumpTarget(SettingsScreen.Page page, String section, String label, int x, int y, int width, Font font, int rowH) {
		jumpTargets.add(SettingsSearchIndex.jumpTarget(page, section, label, x, y, width, font, rowH));
	}

	SettingsSearchJumpTarget jumpTargetAt(int mouseX, int mouseY, int contentScroll, int contentTop, int contentBottom) {
		return SettingsSearchIndex.jumpTargetAt(jumpTargets, mouseX, mouseY, contentScroll, contentTop, contentBottom);
	}

	SettingsSearchJumpTarget jumpTargetForRow(SettingsScreen.Page page, RowText row) {
		return SettingsSearchIndex.jumpTargetForRow(jumpTargets, page, row);
	}

	void clearActiveResultKeys() {
		activeResultKeys.clear();
	}

	void addActiveResultKeys(Collection<String> keys) {
		if (keys != null) {
			activeResultKeys.addAll(keys);
		}
	}

	record QueryChange(boolean changed, int contentScrollAfter) {
	}
}







