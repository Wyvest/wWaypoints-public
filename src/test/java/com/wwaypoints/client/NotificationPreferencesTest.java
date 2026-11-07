package com.wwaypoints.client;

import com.google.gson.Gson;
import com.wwaypoints.client.screen.UiToast;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NotificationPreferencesTest {
    @AfterEach void reset() { NotificationPreferences.bind(null); UiToast.clear(); }

    @Test void defaultsUseThreeSecondPopupsAndKeepAllCategoriesVisible() {
        NotificationPreferences preferences = new NotificationPreferences();
        assertEquals(3_000L, preferences.durationMillis());
        for (var category : NotificationPreferences.Category.values()) assertTrue(preferences.enabled(category));
    }

    @Test void persistedChoicesRoundTripAndNormalizeWithoutSchemaChange() {
        Gson gson = new Gson();
        NotificationPreferences preferences = new NotificationPreferences();
        preferences.setEnabled(NotificationPreferences.Category.PARTY, false);
        preferences.popupDurationSeconds = 10;
        NotificationPreferences restored = gson.fromJson(gson.toJson(preferences), NotificationPreferences.class);
        assertFalse(restored.enabled(NotificationPreferences.Category.PARTY));
        assertTrue(restored.enabled(NotificationPreferences.Category.BACKEND));
        assertEquals(10_000L, restored.durationMillis());
        restored.popupDurationSeconds = -50;
        restored.hiddenCategories = null;
        restored.normalize();
        assertEquals(1_000L, restored.durationMillis());
        restored.popupDurationSeconds = 500;
        restored.normalize();
        assertEquals(30_000L, restored.durationMillis());
        assertTrue(restored.enabled(NotificationPreferences.Category.PARTY));
    }

    @Test void hiddenPopupCategoriesDoNotSuppressUnrelatedTopicsOrResurrect() {
        ModConfig config = new ModConfig();
        NotificationPreferences.bind(config);
        UiToast.post("party", "Party", "Ended", UiToast.Level.WARN, UiToast.Icon.PARTY, 0L);
        UiToast.post("connection", "Backend", "Recovered", UiToast.Level.GOOD, UiToast.Icon.CONNECTION, 0L);
        config.notificationPreferences.setEnabled(NotificationPreferences.Category.PARTY, false);
        assertEquals(java.util.List.of("Recovered"), UiToast.visible(1L).stream().map(UiToast::text).toList());
        UiToast.post("party", "Party", "Hidden", UiToast.Level.WARN, UiToast.Icon.PARTY, 1L);
        config.notificationPreferences.setEnabled(NotificationPreferences.Category.PARTY, true);
        assertEquals(1, UiToast.visible(2L).size());
    }

    @Test void configuredDurationControlsRealPopupExpiry() {
        ModConfig config = new ModConfig();
        config.notificationPreferences.popupDurationSeconds = 12;
        NotificationPreferences.bind(config);
        UiToast.post("delivery", "Received", "New waypoint", UiToast.Level.GOOD, UiToast.Icon.WAYPOINT, 0L);
        assertNotNull(UiToast.current(11_999L));
        assertNull(UiToast.current(12_000L));
    }

    @Test void topicsHaveStableDistinctCategories() {
        assertEquals(NotificationPreferences.Category.BACKEND, NotificationPreferences.categoryForTopic("backend"));
        assertEquals(NotificationPreferences.Category.BACKEND, NotificationPreferences.categoryForTopic("connection"));
        assertEquals(NotificationPreferences.Category.PARTY, NotificationPreferences.categoryForTopic("party"));
        assertEquals(NotificationPreferences.Category.WAYPOINT_RECEIVED, NotificationPreferences.categoryForTopic("delivery"));
        assertEquals(NotificationPreferences.Category.INVITATIONS, NotificationPreferences.categoryForTopic("invitations"));
        assertEquals(NotificationPreferences.Category.SHARED_FOLDER_SYNC, NotificationPreferences.categoryForTopic("folder-sync"));
        assertEquals(NotificationPreferences.Category.SERVER_RESTRICTIONS, NotificationPreferences.categoryForTopic("restrictions"));
        assertNull(NotificationPreferences.categoryForTopic("new-topic"));
    }

    @Test void settingsImportRestoresMissingPreferencesAndClampsDurations() {
        ModConfig missing = ConfigStorage.fromJson("{\"notificationPreferences\":null}");
        assertNotNull(missing.notificationPreferences);
        assertEquals(3, missing.notificationPreferences.popupDurationSeconds);
        ModConfig imported = ConfigStorage.fromJson("{\"notificationPreferences\":{\"popupDurationSeconds\":500,\"hiddenCategories\":[\"PARTY\"]}}");
        assertEquals(30, imported.notificationPreferences.popupDurationSeconds);
        assertFalse(imported.notificationPreferences.enabled(NotificationPreferences.Category.PARTY));
        assertTrue(imported.notificationPreferences.enabled(NotificationPreferences.Category.BACKEND));
    }

    @Test void earlierSeparateDurationsUseNewThreeSecondDefaultAndKeepVisibility() {
        ModConfig imported = ConfigStorage.fromJson("{\"notificationPreferences\":{\"successDurationSeconds\":4,\"warningDurationSeconds\":7,\"errorDurationSeconds\":20,\"hiddenCategories\":[\"PARTY\"]}}");
        assertEquals(3_000L, imported.notificationPreferences.durationMillis());
        assertFalse(imported.notificationPreferences.enabled(NotificationPreferences.Category.PARTY));
    }

    @Test void removedFeedbackCategoriesAreIgnoredWhenImportingOldSettings() {
        ModConfig imported = ConfigStorage.fromJson("{\"notificationPreferences\":{\"menuDurationSeconds\":8,\"hiddenCategories\":[\"ACTION_FEEDBACK\",\"MENU_FEEDBACK\",\"GENERAL\",\"PARTY\"]}}");
        assertEquals(java.util.Set.of(NotificationPreferences.Category.PARTY), imported.notificationPreferences.hiddenCategories);
        assertEquals(3_000L, imported.notificationPreferences.durationMillis());
    }
}
