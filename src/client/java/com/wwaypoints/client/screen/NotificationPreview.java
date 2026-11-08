package com.wwaypoints.client.screen;

import com.wwaypoints.client.NotificationPreferences;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Local samples only: previews never contact the backend or change notification preferences. */
final class NotificationPreview {
	private static final EnumMap<NotificationPreferences.Category, Integer> LAST_SAMPLES =
		new EnumMap<>(NotificationPreferences.Category.class);

	private NotificationPreview() { }

	static void show(NotificationPreferences.Category category) {
		Sample sample = nextSample(category);
		String text = "Preview: " + sample.text();
		UiToast.Icon icon = switch (category) {
			case BACKEND -> UiToast.Icon.CONNECTION;
			case PARTY -> UiToast.Icon.PARTY;
			case WAYPOINT_RECEIVED -> UiToast.Icon.WAYPOINT;
			case INVITATIONS, PRESET_INVITATIONS -> UiToast.Icon.INVITATION;
			case SHARED_FOLDER_SYNC -> UiToast.Icon.FOLDER;
			case SERVER_RESTRICTIONS -> UiToast.Icon.RESTRICTION;
		};
		UiToast.preview(category.label(), text, sample.level(), icon, System.currentTimeMillis());
	}

	/** Each category tracks its own last sample so repeated clicks always show a variation. */
	static synchronized Sample nextSample(NotificationPreferences.Category category) {
		List<Sample> choices = samples(category);
		Integer last = LAST_SAMPLES.get(category);
		int index = ThreadLocalRandom.current().nextInt(choices.size() - (last == null ? 0 : 1));
		if (last != null && index >= last) index++;
		LAST_SAMPLES.put(category, index);
		return choices.get(index);
	}

	private static List<Sample> samples(NotificationPreferences.Category category) {
		return switch (category) {
			case BACKEND -> List.of(
				good("Reconnected to backend successfully."),
				warn("Lost connection to backend. Reconnecting..."),
				bad("Could not connect to backend. Still trying in the background."),
				bad("Your wWaypoints version is outdated. Update to reconnect to wBackend."));
			case PARTY -> List.of(
				warn("The host has disbanded the party."),
				warn("Alex is already in another Party Folder, so they cannot join yours."),
				bad("Could not transfer party leadership. Please try again."));
			case WAYPOINT_RECEIVED -> List.of(
				good("Alex has sent you a waypoint."), good("Sam has sent you a waypoint."),
				good("Steve has sent you a waypoint."));
			case INVITATIONS -> List.of(
				good("Alex sent you waypoints."), good("Sam invited you to a shared folder."),
				good("Steve invited you to a Waypoints party."), good("3 requests are waiting in Waypoints."));
			case PRESET_INVITATIONS -> List.of(
				good("Alex sent you a preset. Open Settings to review it within 2 minutes."),
				good("Sam sent you a preset. Open Settings to review it within 2 minutes."));
			case SHARED_FOLDER_SYNC -> List.of(
				warn("Shared folder not synced: the folder exceeds the item limit."),
				warn("Local edits were kept. Export a copy before rejoining this folder."));
			case SERVER_RESTRICTIONS -> List.of(
				warn("wWaypoints is disabled by the server."),
				warn("Sign modifications are restricted by this server."),
				warn("Toggle Sneak is restricted by this server."));

		};
	}

	private static Sample good(String text) { return new Sample(text, UiToast.Level.GOOD); }
	private static Sample warn(String text) { return new Sample(text, UiToast.Level.WARN); }
	private static Sample bad(String text) { return new Sample(text, UiToast.Level.BAD); }

	record Sample(String text, UiToast.Level level) { }
}
