package com.wwaypoints.client.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Keeps waypoint labels rendering live when Gnetum is installed.
 *
 * <p>Gnetum improves frame times by splitting one HUD update across several frames: each frame
 * draws one "pass" of the HUD into a back framebuffer, and the completed framebuffer is swapped in
 * and re-blitted on the frames in between. That is sound for a hotbar or a health bar, which only
 * change when the game state does, but waypoint labels are derived from the camera every frame.
 * Gnetum's own source treats JourneyMap's waypoint decorations as a special case for the same
 * reason.
 *
 * <p>Gnetum already supports this: an element marked uncached has its GUI submissions deferred and
 * replayed into the real render state every frame instead of being baked into the cached
 * framebuffer. This registers the wWaypoints HUD element and asks Gnetum to stop caching it,
 * through Gnetum's own {@code disableCachingForElement} so an explicit user setting still wins.
 *
 * <p>Everything here is reflective and fails closed: without Gnetum, or against a Gnetum whose
 * internals moved, every method is a no-op and label rendering is unchanged.
 */
public final class GnetumCompat {
	private static final String MOD_ID = "gnetum";
	private static final String ELEMENT_NAME = "wwaypoints";
	private static final String REASON = "wWaypoints labels follow the camera and must not be HUD-cached";

	private static final boolean INSTALLED = isInstalled();

	/** Gnetum builds its element map during start-up; stop retrying once it clearly will not appear. */
	private static final int MAX_ATTEMPTS = 200;

	private static boolean resolutionFailed;
	private static boolean uncachedApplied;
	private static int attempts;
	private static Object waypointElement;
	private static Field currentElementField;

	private GnetumCompat() {
	}

	private static boolean isInstalled() {
		try {
			return LoaderPlatform.isModLoaded(MOD_ID);
		} catch (Throwable ignored) {
			return false;
		}
	}

	/**
	 * Retried from the client tick because Gnetum builds its element map during its own start-up;
	 * the first attempts can run before the map exists.
	 */
	public static void tick() {
		if (!INSTALLED || resolutionFailed || uncachedApplied) {
			return;
		}
		if (++attempts > MAX_ATTEMPTS) {
			resolutionFailed = true;
			return;
		}
		try {
			Class<?> gnetum = Class.forName("me.decce.gnetum.Gnetum");
			Object element = resolveElement(gnetum);
			if (element == null) {
				return;
			}
			Method disable = gnetum.getMethod(
				"disableCachingForElement",
				Class.forName("me.decce.gnetum.CachedElement"),
				String.class
			);
			disable.invoke(null, element, REASON);
			currentElementField = gnetum.getField("currentElement");
			waypointElement = element;
			uncachedApplied = true;
		} catch (Throwable ignored) {
			// Gnetum is present but does not expose this contract; leave its behavior alone.
			resolutionFailed = true;
		}
	}

	@SuppressWarnings("unchecked")
	private static Object resolveElement(Class<?> gnetum) throws Exception {
		Class<?> cachedElement = Class.forName("me.decce.gnetum.CachedElement");
		Object config = gnetum.getField("config").get(null);
		if (config == null) {
			return null;
		}
		Map<String, Object> map = (Map<String, Object>) config.getClass().getField("map").get(config);
		if (map == null) {
			return null;
		}
		Object existing = map.get(ELEMENT_NAME);
		if (existing != null) {
			return existing;
		}
		// Gnetum only discovers legacy HUD callbacks that were registered before it gathered its
		// elements. Registering ourselves keeps the element visible in its configuration screen.
		Object created = cachedElement.getConstructor(String.class).newInstance(ELEMENT_NAME);
		map.put(ELEMENT_NAME, created);
		return created;
	}

	/**
	 * Marks the following GUI submissions as belonging to the uncached wWaypoints element, so
	 * Gnetum replays them into the live render state instead of the cached HUD framebuffer.
	 *
	 * @return the previous current element, to hand back to {@link #end(Object)}.
	 */
	public static Object begin() {
		if (!uncachedApplied || currentElementField == null) {
			return null;
		}
		try {
			Object previous = currentElementField.get(null);
			currentElementField.set(null, waypointElement);
			return previous;
		} catch (Throwable ignored) {
			return null;
		}
	}

	public static void end(Object previous) {
		if (!uncachedApplied || currentElementField == null) {
			return;
		}
		try {
			currentElementField.set(null, previous);
		} catch (Throwable ignored) {
			// Nothing safe to restore; Gnetum resets this at the end of each element anyway.
		}
	}
}
