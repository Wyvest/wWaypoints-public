package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.FactoryResetService;
import com.wwaypoints.client.WaypointMenuContextService;
import com.wwaypoints.client.WaypointTemplates;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Reset All Settings and Factory Reset: the writes and the hold-to-confirm copy every settings UI shows. */
final class SettingsResetActions {
	static final String WARNING = "This cannot be undone.";
	static final String HINT = "Hold the red button for 3 seconds to confirm. Releasing early cancels the countdown.";

	/** What a finished reset reports on the settings page. */
	record Outcome(Component message, ChatFormatting color, boolean success) { }

	private SettingsResetActions() {}

	static String title(boolean settingsOnly) {
		return settingsOnly ? "Reset All Settings" : "Factory Reset wWaypoints";
	}

	static String body(boolean settingsOnly) {
		return settingsOnly ? SettingsResetDescription.SETTINGS + " " + SettingsResetDescription.PRESERVED
			: "All wWaypoints save data, settings, presets, templates, pinned icons, custom icons, backups, and legacy wWaypoints files will be deleted.";
	}

	static String holdLabel(boolean settingsOnly, SettingsResetHold hold, long nowMs) {
		if (hold.isHolding()) return String.format(Locale.ROOT, "Keep holding %.1fs", Math.max(0.0F, hold.remainingMs(nowMs) / 1000.0F));
		return settingsOnly ? "Hold 3s to Reset Settings" : "Hold 3s to Factory Reset";
	}

	static Outcome resetSettings() {
		return settingsOutcome(WaypointsClient.resetConfigToDefaults());
	}

	static Outcome settingsOutcome(boolean saved) {
		return saved
			? new Outcome(Component.literal("Settings reset to defaults. Saved data kept."), ChatFormatting.GREEN, true)
			: new Outcome(Component.literal("Settings reset until you close the game, but could not be saved. Check that the wwaypoints folder is writable."),
				ChatFormatting.RED, false);
	}

	static Outcome factoryReset() {
		FactoryResetService.Result result = FactoryResetService.deleteAllPersistentData();
		if (!result.success()) {
			WaypointsClient.toast("Factory reset incomplete because file cleanup failed.");
			return new Outcome(Component.literal("Factory reset incomplete: " + result.failedPaths().size() + " file(s) could not be deleted."),
				ChatFormatting.RED, false);
		}
		WaypointsClient.waypointManager.clearAll();
		WaypointMenuContextService.clearAll();
		WaypointTemplates.clearNoSave();
		WaypointsClient.resetConfigToDefaults();
		FactoryResetService.restoreShippingLabelDefaults(WaypointsClient.getConfig());
		WaypointsClient.toast("Factory reset complete.");
		return new Outcome(Component.literal("Factory reset complete."), ChatFormatting.GREEN, true);
	}
}
