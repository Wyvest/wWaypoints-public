//? if <1.21.9 && (neoforge || forge) {
/*package com.wwaypoints.client.compat;

import com.mojang.blaze3d.platform.InputConstants;

// NeoForge-safe equivalent of Minecraft's later mouse event value object.
public record MouseButtonEvent(double x, double y, InputConstants.Key buttonInfo) {
	public int button() {
		return buttonInfo != null ? buttonInfo.getValue() : -1;
	}
}
*///?}
