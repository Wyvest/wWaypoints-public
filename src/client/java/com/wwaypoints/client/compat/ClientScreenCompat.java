package com.wwaypoints.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Reads and changes the active screen before and after it moved behind Gui in 26.2. */
public final class ClientScreenCompat {
	private ClientScreenCompat() {
	}

	public static Screen screen(Minecraft client) {
		if (client == null) return null;
		//? if >=26.2
		//return client.gui != null ? client.gui.screen() : null;
		//? if <26.2
		return client.screen;
	}

	/** Opens {@code screen}, or closes the current one for null, without forcing a frame from 26.2. */
	public static void show(Minecraft client, Screen screen) {
		//? if >=26.2 {
		/*java.util.function.Consumer<Screen> open = client.gui::setScreen;
		open.accept(screen);
		*///?} else {
		client.setScreen(screen);
		//?}
	}

	/** Lays out a screen that is not the one being shown. */
	public static void initHidden(Minecraft client, Screen screen, int width, int height) {
		//? if >=1.21.11 {
		screen.init(width, height);
		//?} else
		//screen.init(client, width, height);
	}

	/** Runs {@code task} after the current screen change has finished. */
	public static void runLater(Minecraft client, Runnable task) {
		//? if >=1.21.2 {
		client.schedule(task);
		//?} else
		//client.tell(task);
	}

	/** Changes only which screen counts as current, without opening or closing anything. */
	public static void setCurrent(Minecraft client, Screen screen) {
		//? if >=26.2 {
		/*try {
			var field = net.minecraft.client.gui.Gui.class.getDeclaredField("screen");
			field.setAccessible(true);
			field.set(client.gui, screen);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Could not access the current screen", e);
		}
		*///?} else {
		client.screen = screen;
		//?}
	}
}
