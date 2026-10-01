package com.wwaypoints.client.screen;

import com.wwaypoints.client.dev.DeveloperPreviewState;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsDevPageTest {
	private final String previous = System.getProperty(DeveloperPreviewState.ENABLE_PROPERTY);
	@AfterEach void restore() {
		if (previous == null) System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		else System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, previous);
	}

	@Test void devNavigationRequiresBothLaunchFlagAndCommandOpenedMenu() {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		assertTrue(SettingsNavigationModel.sidebarEntries().stream().noneMatch(entry -> entry.page == SettingsScreen.Page.DEV));
		var entries = SettingsNavigationModel.sidebarEntries(true);
		assertEquals(SettingsScreen.Page.DEV, entries.get(entries.size() - 1).page);
		assertEquals(SettingsNavigationModel.sidebarEntries().size() + 1, entries.size());
		assertFalse(SettingsSearchCoordinator.searchablePages().contains(SettingsScreen.Page.DEV));
		System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		assertTrue(SettingsNavigationModel.sidebarEntries(true).stream().noneMatch(entry -> entry.page == SettingsScreen.Page.DEV));
	}

	@Test void promotionDateRejectsIncompleteAndInvalidCalendarDates() {
		assertEquals(LocalDate.of(2026, 10, 31), SettingsDevPage.validDate("2026-10-31"));
		assertNull(SettingsDevPage.validDate("2026-02-30"));
		assertNull(SettingsDevPage.validDate("2026-10-"));
		assertNull(SettingsDevPage.validDate(""));
	}
}
