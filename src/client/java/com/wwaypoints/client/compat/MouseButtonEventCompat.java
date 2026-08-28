//? if <1.21.9 && (neoforge || forge) {
/*package com.wwaypoints.client.compat;

import com.mojang.blaze3d.platform.InputConstants;

public record MouseButtonEventCompat(double x, double y, InputConstants.Key buttonInfo) {
	public int button() { return buttonInfo != null ? buttonInfo.getValue() : -1; }
}
*///?}
