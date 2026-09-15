package com.wwaypoints.client;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Carries per-draw icon alpha without changing the item model identity used by
 * Minecraft's GUI item atlas. Keys stay alive through GUI submission and are
 * released automatically with their render states.
 */
public final class WaypointIconAlphaRegistry {
	private static final Map<Object, Integer> ALPHA_BY_RENDER_STATE = Collections.synchronizedMap(new WeakHashMap<>());

	private static final ThreadLocal<Integer> DRAW_ALPHA = new ThreadLocal<>();

	public static void renderWithAlpha(int alpha, Runnable draw) {
		Integer previous = DRAW_ALPHA.get();
		DRAW_ALPHA.set(Math.max(0, Math.min(255, alpha)));
		try { draw.run(); } finally {
			if (previous == null) DRAW_ALPHA.remove(); else DRAW_ALPHA.set(previous);
		}
	}

	public static void capture(Object state) {
		Integer alpha = DRAW_ALPHA.get();
		if (alpha != null) register(state, alpha);
	}

	private WaypointIconAlphaRegistry() {
	}

	public static void register(Object renderState, int alpha) {
		if (renderState == null) {
			return;
		}
		ALPHA_BY_RENDER_STATE.put(renderState, Math.max(0, Math.min(255, alpha)));
	}

	public static int alphaFor(Object renderState) {
		if (renderState == null) {
			return -1;
		}
		Integer alpha = ALPHA_BY_RENDER_STATE.get(renderState);
		return alpha != null ? alpha : -1;
	}
}
