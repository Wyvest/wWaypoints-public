package com.wwaypoints.client.compat;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** Creates chat actions across the record-based event migration in 1.21.5. */
public final class ChatCompat {
	private ChatCompat() {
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
