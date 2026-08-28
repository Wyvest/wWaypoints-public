package com.wwaypoints.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Client-only chat and overlay messages across the 26.x chat-source split. */
public final class ClientMessageCompat {
	private ClientMessageCompat() {
	}

	public static void overlay(Minecraft client, Component message) {
		if (client == null || client.player == null || message == null) return;
		//? if <26.1
		client.player.displayClientMessage(message, true);
		//? if >=26.1
		//client.player.sendOverlayMessage(message);
	}

	public static void chat(Minecraft client, Component message) {
		if (client == null || client.gui == null || message == null) return;
		//? if <26.1
		client.gui.getChat().addMessage(message);
		//? if >=26.1
		//client.gui.getChat().addClientSystemMessage(message);
	}
}
