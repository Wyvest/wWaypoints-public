//? if <1.21.9 && fabric {
/*package net.minecraft.client.input;

import com.mojang.blaze3d.platform.InputConstants;

// Source-compatibility value object for the pre-1.21.9 scalar mouse API.
public record MouseButtonEvent(double x, double y, InputConstants.Key buttonInfo) {
	public int button() {
		return buttonInfo != null ? buttonInfo.getValue() : -1;
	}
}
*///?}
