package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.NotificationPreferences;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;

/** Notification presentation controls; delivery and sharing state remain independent. */
final class SettingsNotificationsPage {
	private SettingsNotificationsPage() { }

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		NotificationPreferences preferences = NotificationPreferences.current();
		int y = SettingsContentRows.addHeader(screen, startY, "Duration");
		y = duration(screen, y, btnH, rowGap, "Popup duration",
			"How long all notification popup cards stay visible.",
			() -> preferences.popupDurationSeconds, v -> preferences.popupDurationSeconds = v, 1, NotificationPreferences.MAX_POPUP_DURATION_SECONDS,
			NotificationPreferences.DEFAULT_POPUP_DURATION_SECONDS);
		y = SettingsContentRows.addSectionSpacer(screen, y, 10);
		y = SettingsContentRows.addHeader(screen, y, "Show notifications");
		for (NotificationPreferences.Category category : NotificationPreferences.Category.values()) {
			y = SettingsRowControls.addToggleRowWithPreview(screen, y, btnH, rowGap, category.label(), category.description(),
				SettingsDefaults.toggle(() -> preferences.enabled(category), new NotificationPreferences().enabled(category)), enabled -> {
					preferences.setEnabled(category, enabled);
					WaypointsClient.saveConfig();
				}, () -> NotificationPreview.show(category));
		}
	}

	private static int duration(SettingsScreen screen, int y, int height, int gap, String label,
		String description, IntSupplier getter, IntConsumer setter, int min, int max, int defaultValue) {
		RangedIntSlider slider = new RangedIntSlider(0, 0, 10, height, getter, value -> {
			setter.accept(value);
			WaypointsClient.saveConfig();
		}, min, max, 1, value -> Component.literal(value == 0 ? "Default" : value + " s"), defaultValue);
		return SettingsContentRows.addSettingRow(screen, y, height, gap, label, description, slider);
	}
}
