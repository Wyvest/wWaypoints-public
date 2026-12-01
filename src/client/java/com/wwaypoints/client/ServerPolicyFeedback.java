package com.wwaypoints.client;

import com.wwaypoints.client.screen.UiToast;
import net.minecraft.client.Minecraft;

/** Restriction notices remain visible while the rest of the mod is disabled. */
public final class ServerPolicyFeedback {
	public static final String DISABLED_MESSAGE = "wWaypoints is disabled by the server.";
	private static final String TOPIC = "restrictions";
	private ServerPolicyFeedback() {}

	public static void policyChanged(int previousMask, int mask) {
		String message = WUtilityRestrictions.notificationText(mask);
		if (message.equals(WUtilityRestrictions.notificationText(previousMask))) return;
		long now = System.currentTimeMillis();
		if (!message.isEmpty()) show(message, now);
		else UiToast.clear(TOPIC);
	}

	private static void show(String message, long now) {
		UiToast.post(TOPIC, "wUtilities", message,
			UiToast.Level.WARN, UiToast.Icon.RESTRICTION, now);
	}

	public static boolean rejectIfDisabled(Minecraft client) {
		if (ServerFeaturePolicy.allowsMod()) return false;
		String message = WUtilityRestrictions.notificationText(ServerFeaturePolicy.disabledMask());
		if (!message.isEmpty()) show(message, System.currentTimeMillis());
		return true;
	}
}
