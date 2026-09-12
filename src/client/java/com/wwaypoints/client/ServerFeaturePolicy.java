package com.wwaypoints.client;

import com.wwaypoints.WaypointsMod;
import com.wwaypoints.protocol.WaypointsFeature;
import com.wwaypoints.protocol.WaypointsPolicyPayload;
import java.util.concurrent.CopyOnWriteArrayList;

/** Connection-scoped policy received from the current multiplayer server. */
public final class ServerFeaturePolicy {
	private static final CopyOnWriteArrayList<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
	private static volatile int disabledMask;

	private ServerFeaturePolicy() {}

	public static boolean apply(WaypointsPolicyPayload payload) {
		if (payload == null || !payload.valid()) {
			WaypointsMod.LOGGER.warn("Ignoring malformed wwaypoints:policy payload");
			return false;
		}
		if (payload.protocolVersion() != WaypointsPolicyPayload.PROTOCOL_VERSION) {
			WaypointsMod.LOGGER.warn(
				"Ignoring unsupported wwaypoints:policy protocol version {} (supported={})",
				payload.protocolVersion(), WaypointsPolicyPayload.PROTOCOL_VERSION);
			return false;
		}
		disabledMask = payload.disabledMask();
		WaypointsMod.LOGGER.info("Applied server wWaypoints policy: disabledMask={}", disabledMask);
		notifyListeners();
		return true;
	}

	public static void reset() {
		boolean changed = disabledMask != 0;
		disabledMask = 0;
		if (changed) notifyListeners();
	}

	public static boolean allows(WaypointsFeature feature) {
		if (feature == null) return false;
		int mask = disabledMask;
		return (mask & WaypointsFeature.ENTIRE_MOD.mask()) == 0 && (mask & feature.mask()) == 0;
	}

	public static boolean allowsMod() {
		return allows(WaypointsFeature.ENTIRE_MOD);
	}

	public static boolean suppressesSignEditor(ModConfig config) {
		return allows(WaypointsFeature.SIGN_MODIFICATIONS) && config != null && !config.signGuiPopup;
	}

	public static int disabledMask() {
		return disabledMask;
	}

	public static void addListener(Runnable listener) {
		if (listener != null) LISTENERS.addIfAbsent(listener);
	}

	private static void notifyListeners() {
		for (Runnable listener : LISTENERS) {
			try {
				listener.run();
			} catch (RuntimeException exception) {
				WaypointsMod.LOGGER.warn("wWaypoints policy listener failed", exception);
			}
		}
	}
}
