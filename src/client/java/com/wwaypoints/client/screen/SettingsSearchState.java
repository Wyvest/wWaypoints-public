package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.List;

final class SettingsSearchState {
	private final List<SettingsSearchEntry> entries = new ArrayList<>();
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
		cachedResults = List.of();
	}

	void resetForInit() {
		entries.clear();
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

	record QueryChange(boolean changed, int contentScrollAfter) {
	}
}







