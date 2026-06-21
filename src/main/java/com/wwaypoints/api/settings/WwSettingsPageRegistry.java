package com.wwaypoints.api.settings;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.Identifier;

public final class WwSettingsPageRegistry {
	private static final List<WwSettingsPage> PAGES = new ArrayList<>();

	private WwSettingsPageRegistry() {
	}

	public static synchronized void register(WwSettingsPage page) {
		if (page == null || page.id() == null) {
			throw new IllegalArgumentException("settings page and id must not be null");
		}
		PAGES.removeIf(existing -> existing.id().equals(page.id()));
		PAGES.add(page);
		PAGES.sort(Comparator.comparing(pageEntry -> pageEntry.id().toString()));
	}

	public static synchronized List<WwSettingsPage> pages() {
		return List.copyOf(PAGES);
	}

	public static synchronized WwSettingsPage firstPage() {
		return PAGES.isEmpty() ? null : PAGES.get(0);
	}

	public static synchronized boolean hasPages() {
		return !PAGES.isEmpty();
	}

	public static synchronized boolean hasPage(Identifier id) {
		return PAGES.stream().anyMatch(page -> page.id().equals(id));
	}
}
