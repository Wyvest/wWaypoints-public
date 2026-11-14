package com.wwaypoints.client.screen;

import com.wwaypoints.client.NotificationPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Thread-safe, informational notices. They never take focus or consume input. */
public record UiToast(String title, String text, Level level, Icon icon, long postedAtMs, long lifetimeMs) {
	public enum Level { GOOD, WARN, BAD }

	/** Existing 16-pixel UI assets, drawn at their native size. */
	public enum Icon {
		INFO("invite_info"), INVITATION("invitation"), WAYPOINT("nav_waypoints"),
		FOLDER("folder_closed"), RESTRICTION("lock"), PARTY("disband16"), CONNECTION("link");

		private final String asset;
		Icon(String asset) { this.asset = "textures/gui/icons/" + asset + ".png"; }
		public String asset() { return asset; }
	}

	public static final long DEFAULT_LIFETIME_MS = NotificationPreferences.DEFAULT_POPUP_DURATION_SECONDS * 1_000L;
	private static final int MAX_NOTICES = 4;
	private static final Map<String, UiToast> NOTICES = new LinkedHashMap<>();

	public static void post(String text, Level level, long nowMs) {
		post("status", "wWaypoints", text, level, Icon.INFO, nowMs);
	}

	/** Replace stale state for this topic without erasing unrelated invitations or restrictions. */
	public static synchronized void post(String topic, String title, String text, Level level, Icon icon, long nowMs) {
		post(topic, title, text, level, icon, nowMs, false);
	}

	/** Explicit user previews bypass visibility without changing the saved category switch. */
	public static synchronized void preview(String title, String text, Level level, Icon icon, long nowMs) {
		post("preview", title, text, level, icon, nowMs, true);
	}

	private static void post(String topic, String title, String text, Level level, Icon icon, long nowMs, boolean preview) {
		if (topic == null || topic.isBlank() || text == null || text.isBlank()) return;
		prune(nowMs);
		if (com.wwaypoints.client.sharing.SharingAvailability.outdated()
			&& com.wwaypoints.client.sharing.SharingAvailability.backendNotice(topic)) return;
		if (!preview && !NotificationPreferences.current().enabled(NotificationPreferences.categoryForTopic(topic))) {
			NOTICES.remove(topic);
			return;
		}
		NOTICES.remove(topic);
		NOTICES.put(topic, new UiToast(title == null ? "" : title, text,
			level, icon == null ? Icon.INFO : icon, nowMs, NotificationPreferences.current().durationMillis()));
		while (NOTICES.size() > MAX_NOTICES) NOTICES.remove(NOTICES.keySet().iterator().next());
	}

	/** Newest first; the renderer uses a snapshot so network callbacks cannot mutate it. */
	public static synchronized List<UiToast> visible(long nowMs) {
		prune(nowMs);
		List<UiToast> result = new ArrayList<>(NOTICES.values());
		Collections.reverse(result);
		return List.copyOf(result);
	}

	public static UiToast current(long nowMs) {
		List<UiToast> visible = visible(nowMs);
		return visible.isEmpty() ? null : visible.get(0);
	}

	public static synchronized void clear(String topic) { NOTICES.remove(topic); }
	public static synchronized void clear() { NOTICES.clear(); }

	private static void prune(long nowMs) {
		NOTICES.entrySet().removeIf(entry -> entry.getValue().expired(nowMs)
			|| com.wwaypoints.client.sharing.SharingAvailability.outdated()
				&& com.wwaypoints.client.sharing.SharingAvailability.backendNotice(entry.getKey())
			|| !entry.getKey().equals("preview") && !NotificationPreferences.current().enabled(NotificationPreferences.categoryForTopic(entry.getKey())));
	}

	public boolean expired(long nowMs) { return nowMs - postedAtMs >= lifetimeMs; }

	public float progress(long nowMs) {
		if (lifetimeMs <= 0L) return 1f;
		return Math.max(0f, Math.min(1f, (float) (nowMs - postedAtMs) / lifetimeMs));
	}
}
