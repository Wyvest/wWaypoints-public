package com.wwaypoints.client;

import net.minecraft.client.input.MouseButtonEvent;

/**
 * Builds a mouse event the way the game delivers one on each version.
 *
 * Minecraft moved to SDL button numbering in 26.3, where the left button is 1 and not 0, and the
 * production code reads a button through SdlInputCompat (a Stonecutter replacement rewrites
 * "event.button()" into that conversion). A test that writes a raw 0 for "left" therefore hands
 * that conversion a button the game would never send -- it maps to -1 -- so the test exercises
 * nothing it meant to and fails for a reason that has nothing to do with the behaviour under test.
 *
 * Take the legacy button every caller already thinks in (0 left, 1 right, 2 middle) and produce
 * whatever that means on the target version.
 */
public final class TestMouseEvents {
	private TestMouseEvents() { }

	public static MouseButtonEvent at(double x, double y, int legacyButton) {
		//? if >=26.3 {
		/*return com.wwaypoints.client.compat.SdlInputCompat.mouseEvent(x, y, legacyButton);
		*///?} else if >=1.21.9 {
		return new MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(legacyButton, 0));
		//?} else {
		/*return new MouseButtonEvent(x, y, com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(legacyButton));
		*///?}
	}

	/** The left button, which is what nearly every interaction test means. */
	public static MouseButtonEvent leftClick(double x, double y) {
		return at(x, y, 0);
	}
}
