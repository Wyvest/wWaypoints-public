package com.wwaypoints.client.screen;

import com.wwaypoints.client.hoplite.HoplitePartyIntegration;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Formats Party Folder presence without mixing Hoplite and wWaypoints connectivity. */
final class PartyMemberPresence {
	private PartyMemberPresence() { }

	static String offlineLabel(long offlineUntilMs, long nowMs) {
		if (offlineUntilMs <= 0L) return "";
		long seconds = Math.max(0L, (offlineUntilMs - nowMs + 999L) / 1000L);
		return "Offline [" + seconds / 60L + "m " + seconds % 60L + "s]";
	}

	static long visibleOfflineUntil(String username, boolean wwaypointsConnected) {
		long deadline = HoplitePartyIntegration.offlineUntil(username);
		return visibleOfflineUntil(deadline, HoplitePartyIntegration.disconnectConfirmed(username),
			wwaypointsConnected);
	}

	static long visibleOfflineUntil(long deadline, boolean disconnectConfirmed, boolean wwaypointsConnected) {
		return deadline > 0L && (disconnectConfirmed || !wwaypointsConnected) ? deadline : 0L;
	}

	static List<Component> tooltip(boolean wwaypointsUser, boolean connected, boolean paid) {
		if (!wwaypointsUser || !connected) {
			return List.of(Component.literal("wWaypoints not connected").withStyle(ChatFormatting.GRAY));
		}
		return List.of(
			Component.literal("wWaypoints Connected").withStyle(ChatFormatting.GREEN),
			Component.literal(paid ? "Patreon Active" : "Free User")
				.withStyle(paid ? ChatFormatting.GOLD : ChatFormatting.GRAY)
		);
	}
}
