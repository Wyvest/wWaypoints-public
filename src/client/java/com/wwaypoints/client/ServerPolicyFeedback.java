package com.wwaypoints.client;

import com.wwaypoints.client.compat.ClientMessageCompat;
import com.wwaypoints.client.screen.UiToast;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Restriction notices remain visible while the rest of the mod is disabled. */
public final class ServerPolicyFeedback {
	public static final String DISABLED_MESSAGE = "wWaypoints is disabled by the server.";
	private static String lastNotice = "";
	private ServerPolicyFeedback() {}

	public static void policyChanged(int previousMask, int mask) {
		String message = WUtilityRestrictions.notificationText(mask);
		if (message.equals(WUtilityRestrictions.notificationText(previousMask))) return;
		long now = System.currentTimeMillis();
		if (!message.isEmpty()) UiToast.post(message, UiToast.Level.WARN, now);
		else {
			UiToast current = UiToast.current(now);
			if (current != null && current.text().equals(lastNotice)) UiToast.clear();
		}
		lastNotice = message;
	}

	public static boolean rejectIfDisabled(Minecraft client) {
		if (ServerFeaturePolicy.allowsMod()) return false;
		if (client != null && client.gui != null) {
			ClientMessageCompat.overlay(client, Component.literal(DISABLED_MESSAGE).withStyle(ChatFormatting.GRAY));
		}
		return true;
	}
}
