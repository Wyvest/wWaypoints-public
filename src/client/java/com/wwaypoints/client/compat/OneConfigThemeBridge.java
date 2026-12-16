package com.wwaypoints.client.compat;

import com.wwaypoints.WaypointsMod;

/** Detects OneConfig's optional public UI API without loading Compose on other installations. */
public final class OneConfigThemeBridge {
	private static final String THEME_API = "org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme";
	private static boolean resolved;
	private static boolean available;

	private OneConfigThemeBridge() {}

	public static boolean available() {
		if (!resolved) {
			resolved = true;
			if (LoaderPlatform.isModLoaded("oneconfig")) {
				try {
					Class.forName(THEME_API);
					available = true;
				} catch (ReflectiveOperationException | LinkageError e) {
					WaypointsMod.LOGGER.debug("OneConfig theme API unavailable", e);
				}
			}
		}
		return available;
	}
}
