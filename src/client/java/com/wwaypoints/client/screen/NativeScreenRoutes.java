package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsMod;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.screens.Screen;

/**
 * Swaps a classic wWaypoints screen for its OneClient-native window while the theme follows
 * OneClient. The optional OneClient module installs the replacer; every other install keeps
 * the classic screen untouched.
 */
public final class NativeScreenRoutes {
	private static volatile UnaryOperator<Screen> replacer;

	private NativeScreenRoutes() {
	}

	public static void install(UnaryOperator<Screen> value) {
		replacer = value;
	}

	/** The screen to show instead of {@code screen}; returns {@code screen} when nothing replaces it. */
	public static Screen route(Screen screen) {
		UnaryOperator<Screen> current = replacer;
		if (current == null || screen == null || !OneConfigSettingsEntry.nativeUi()) return screen;
		try {
			Screen routed = current.apply(screen);
			return routed != null ? routed : screen;
		} catch (RuntimeException | LinkageError e) {
			WaypointsMod.LOGGER.warn("Could not open the OneClient version of {}", screen.getClass().getSimpleName(), e);
			return screen;
		}
	}
}
