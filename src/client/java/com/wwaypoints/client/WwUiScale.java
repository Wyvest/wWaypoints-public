package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class WwUiScale {
	private WwUiScale() {}

	/**
	 * Scale factor for waypoint menus. When enabled, menus render as if Minecraft GUI scale was {@link WwConfig#waypointMenuGuiScale}.
	 * When {@link WwConfig#ignoreMinecraftGuiScale} is OFF, this returns 1.0.
	 */
	public static float menuScaleFactor(Minecraft mc, WwConfig cfg) {
		if (cfg == null || !cfg.ignoreMinecraftGuiScale) {
			return 1.0f;
		}
		if (mc == null || mc.getWindow() == null) {
			return 1.0f;
		}
		double actual = mc.getWindow().getGuiScale();
		if (!(actual > 0.0)) {
			return 1.0f;
		}
		float desired = cfg.waypointMenuGuiScale;
		if (!(desired >= 1.0f && desired <= 5.0f)) {
			desired = Mth.clamp(desired, 1.0f, 5.0f);
			if (!(desired >= 1.0f && desired <= 5.0f)) {
				desired = 3.0f;
			}
		}
		float factor = (float) (desired / actual);
		// Clamp to keep screens usable even with extreme GUI scale mismatches.
		return Mth.clamp(factor, 0.25f, 5.00f);
	}

	public static int s(int base, float factor, int min) {
		return Math.max(min, Math.round(base * factor));
	}

	public static int s(int base, float factor) {
		return s(base, factor, 1);
	}

	public static float sf(float base, float factor) {
		return base * factor;
	}
}
