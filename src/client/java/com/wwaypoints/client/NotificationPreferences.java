package com.wwaypoints.client;

import java.util.HashSet;
import java.util.Set;

/** Player-owned notification visibility and timing; never controls transport or acknowledgements. */
public final class NotificationPreferences {
    public enum Category {
        BACKEND("wBackend", "Connection loss, reconnection, retry exhaustion, and outdated client notices."),
        PARTY("Party notifications", "Party disbanding and members unable to join your Party Folder."),
        WAYPOINT_RECEIVED("Received waypoints", "Waypoints delivered by another player."),
        INVITATIONS("Sharing invitations", "Waypoint, shared-folder, and party invitations, including request summaries."),
        PRESET_INVITATIONS("Preset invitations", "A sound and popup when someone sends a preset. Invitations stay in Settings for two minutes."),
        SHARED_FOLDER_SYNC("Shared folder sync", "Folder size limits and synchronization paused to preserve local edits."),
        SERVER_RESTRICTIONS("Server restrictions", "Features restricted or disabled by the server.");

        private final String label;
        private final String description;
        Category(String label, String description) { this.label = label; this.description = description; }
        public String label() { return label; }
        public String description() { return description; }
    }

    public static final int DEFAULT_POPUP_DURATION_SECONDS = 3;
    public static final int MAX_POPUP_DURATION_SECONDS = 30;
    public int popupDurationSeconds = DEFAULT_POPUP_DURATION_SECONDS;
    public Set<Category> hiddenCategories = new HashSet<>();
    private static final NotificationPreferences DEFAULTS = new NotificationPreferences();
    private static volatile ModConfig activeConfig;

    public static void bind(ModConfig config) { activeConfig = config; }
    public static NotificationPreferences current() {
        ModConfig config = activeConfig;
        return config != null && config.notificationPreferences != null ? config.notificationPreferences : DEFAULTS;
    }

    public boolean enabled(Category category) {
        return category == null || hiddenCategories == null || !hiddenCategories.contains(category);
    }

    public void setEnabled(Category category, boolean enabled) {
        if (hiddenCategories == null) hiddenCategories = new HashSet<>();
        if (enabled) hiddenCategories.remove(category); else hiddenCategories.add(category);
    }

    public void normalize() {
        popupDurationSeconds = clampPopupSeconds(popupDurationSeconds);
        if (hiddenCategories == null) hiddenCategories = new HashSet<>();
        hiddenCategories.remove(null);
    }

    public long durationMillis() {
        return clampPopupSeconds(popupDurationSeconds) * 1_000L;
    }

    public static Category categoryForTopic(String topic) {
        return switch (topic) {
            case "connection", "backend" -> Category.BACKEND;
            case "party" -> Category.PARTY;
            case "delivery" -> Category.WAYPOINT_RECEIVED;
            case "invitations" -> Category.INVITATIONS;
            case "preset-invitations" -> Category.PRESET_INVITATIONS;
            case "folder-sync" -> Category.SHARED_FOLDER_SYNC;
            case "restrictions" -> Category.SERVER_RESTRICTIONS;
            default -> null;
        };
    }

    private static int clampPopupSeconds(int value) { return Math.max(1, Math.min(MAX_POPUP_DURATION_SECONDS, value)); }

}
