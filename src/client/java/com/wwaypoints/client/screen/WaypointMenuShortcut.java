package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsMod;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/** Adds a compact wWaypoints shortcut beside vanilla's Options button. */
public final class WaypointMenuShortcut {
	private static final int BUTTON_SIZE = 20;
	private static final int GAP = 4;
	private static boolean registered;

	private WaypointMenuShortcut() {}

	public static synchronized void register() {
		if (registered) return;
		registered = true;
		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			List<AbstractWidget> widgets = Screens.getButtons(screen);
			AbstractWidget anchor;
			String anchorName;
			if (screen instanceof PauseScreen) {
				anchor = findButton(widgets, "menu.options");
				anchorName = "Options";
			} else if (screen instanceof TitleScreen) {
				anchor = findButton(widgets, "menu.online");
				anchorName = "Minecraft Realms";
			} else {
				return;
			}
			if (anchor == null || anchor.getX() < BUTTON_SIZE + GAP) return;

			WaypointMenuHeadTexture.request(minecraft);
			widgets.add(new WaypointMenuHeadButton(
				anchor.getX() - BUTTON_SIZE - GAP,
				anchor.getY() + (anchor.getHeight() - BUTTON_SIZE) / 2,
				BUTTON_SIZE,
				() -> minecraft.setScreen(new SettingsScreen(screen))
			));
			WaypointsMod.LOGGER.info(
				"wWaypoints menu shortcut added left of {}: screen={}",
				anchorName, screen.getClass().getSimpleName()
			);
		});
	}

	private static AbstractWidget findButton(List<AbstractWidget> widgets, String translationKey) {
		Component label = Component.translatable(translationKey);
		for (AbstractWidget widget : widgets) {
			if (widget.getMessage().equals(label)
				|| widget.getMessage().getString().equals(label.getString())) {
				return widget;
			}
		}
		return null;
	}
}
