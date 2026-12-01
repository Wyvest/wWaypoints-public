package com.wwaypoints.client.compat;

import com.wwaypoints.WaypointsMod;
import java.lang.reflect.Method;
import java.util.Arrays;

/** Reads OneConfig's optional public theme API without loading Compose on other installations. */
public final class OneConfigThemeBridge {
	private static final String THEME_API = "org.polyfrost.oneconfig.api.ui.v1.theme.";
	private static boolean resolved;
	private static Api api;
	private static Object lastTheme;
	private static Palette palette;
	private static int lastAccent;

	private OneConfigThemeBridge() {}

	public static boolean available() {
		if (!resolved) {
			resolved = true;
			if (LoaderPlatform.isModLoaded("oneconfig")) {
				try {
					api = new Api();
				} catch (ReflectiveOperationException | LinkageError e) {
					WaypointsMod.LOGGER.debug("OneConfig theme API unavailable", e);
				}
			}
		}
		return api != null;
	}

	public static Palette colors() {
		if (!available()) return null;
		try {
			Object theme = api.active.invoke(null);
			if (theme == lastTheme && palette == null) return null;
			if (theme == null || theme == api.minecraftDark.invoke(null) || theme == api.minecraftLight.invoke(null)) {
				lastTheme = theme;
				palette = null;
				return null;
			}
			int accent = api.accent(theme);
			if (theme == lastTheme && accent == lastAccent) return palette;
			lastTheme = theme;
			lastAccent = accent;
			palette = new Palette(
				api.argb(api.page, theme), api.argb(api.sidebar, theme), api.argb(api.card, theme),
				api.argb(api.control, theme), api.argb(api.popup, theme), api.argb(api.border, theme),
				api.argb(api.text, theme), api.argb(api.muted, theme), accent, api.argb(api.thumb, theme),
				api.argb(api.scrim, theme), api.argb(api.shadow, theme),
				(boolean) api.light.invoke(theme), (boolean) api.shadowEnabled.invoke(theme)
			);
			return palette;
		} catch (ReflectiveOperationException | LinkageError e) {
			api = null;
			palette = null;
			WaypointsMod.LOGGER.warn("Could not read the active OneConfig theme", e);
			return null;
		}
	}

	public record Palette(int page, int sidebar, int card, int control, int popup, int border,
						  int text, int muted, int accent, int thumb, int scrim, int shadow, boolean light, boolean shadowEnabled) {}

	private static final class Api {
		final Method active, minecraftDark, minecraftLight, toArgb;
		final Method page, sidebar, card, control, popup, border, text, muted, thumb, accentText, scrim, shadow, light, shadowEnabled;
		final Method liveAccent;

		Api() throws ReflectiveOperationException {
			Class<?> apiClass = Class.forName(THEME_API + "OneConfigTheme");
			Class<?> themeClass = Class.forName(THEME_API + "OneConfigUITheme");
			active = apiClass.getMethod("getActive");
			minecraftDark = apiClass.getMethod("getMINECRAFT_DARK");
			minecraftLight = apiClass.getMethod("getMINECRAFT_LIGHT");
			toArgb = colorMethod(Class.forName("androidx.compose.ui.graphics.ColorKt"), "toArgb", 1);
			page = colorMethod(themeClass, "getPageBackground", 0);
			sidebar = colorMethod(themeClass, "getSidebarBackground", 0);
			card = colorMethod(themeClass, "getModCardBackground", 0);
			control = colorMethod(themeClass, "getComponentBackground", 0);
			popup = colorMethod(themeClass, "getPopupBackground", 0);
			border = colorMethod(themeClass, "getBorderColor", 0);
			text = colorMethod(themeClass, "getTextColor", 0);
			muted = colorMethod(themeClass, "getMutedText", 0);
			thumb = colorMethod(themeClass, "getControlThumbColor", 0);
			accentText = colorMethod(themeClass, "getAccentTextColor", 0);
			liveAccent = findLiveAccent();
			scrim = colorMethod(themeClass, "getScrimColor", 0);
			shadow = colorMethod(themeClass, "getShadowColor", 0);
			light = themeClass.getMethod("isLight");
			shadowEnabled = themeClass.getMethod("getShadowEnabled");
		}

		private static Method colorMethod(Class<?> owner, String name, int parameters) throws NoSuchMethodException {
			// Kotlin mangles JVM names that use Compose's inline Color type.
			return Arrays.stream(owner.getMethods())
				.filter(method -> method.getParameterCount() == parameters)
				.filter(method -> method.getName().equals(name) || method.getName().startsWith(name + "-"))
				.findFirst().orElseThrow(() -> new NoSuchMethodException(owner.getName() + "." + name));
		}

		private static Method findLiveAccent() {
			// OneConfig's public accent getter is composable. The 1.10.x implementation
			// also exposes a non-composable value that includes custom and player palettes.
			try {
				return colorMethod(Class.forName("org.polyfrost.oneconfig.internal.ui.themes.ProviderKt"), "getAccent", 0);
			} catch (ReflectiveOperationException | LinkageError e) {
				return null;
			}
		}

		int accent(Object theme) throws ReflectiveOperationException {
			if (liveAccent != null) {
				try {
					return argb(liveAccent, null);
				} catch (ReflectiveOperationException | LinkageError e) {
					// The public theme remains usable if the implementation detail changes.
				}
			}
			return argb(accentText, theme);
		}

		int argb(Method getter, Object theme) throws ReflectiveOperationException {
			return (int) toArgb.invoke(null, getter.invoke(theme));
		}
	}
}
