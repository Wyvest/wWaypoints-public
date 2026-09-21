package com.wwaypoints.client.compat;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** Isolates native chat event and message-routing version boundaries. */
public final class ChatCompat {
	private ChatCompat() {
	}

	public static boolean isServerSystemMessage(boolean systemMessageFlag) {
		// Since 26.1, overlays have their own handler and this flag identifies server origin.
		// Earlier versions pass the overlay flag instead.
		//? if >=26.1 {
		/*return systemMessageFlag;
		*///?} else {
		return !systemMessageFlag;
		//?}
	}

	public static ClickEvent runCommand(String command) {
		//? if >=1.21.5 {
		return new ClickEvent.RunCommand(command);
		//?} else {
		/*return new ClickEvent(ClickEvent.Action.RUN_COMMAND, command);
		*///?}
	}

	public static HoverEvent showText(Component text) {
		//? if >=1.21.5 {
		return new HoverEvent.ShowText(text);
		//?} else {
		/*return new HoverEvent(HoverEvent.Action.SHOW_TEXT, text);
		*///?}
	}
}
