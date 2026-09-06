package com.wwaypoints.client.label.preset;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.sharing.ReceivedLabelAppearanceService;

/** Resolves effective preset composition, globals, and scale curves for a waypoint. */
public final class LabelPresetResolver {
	private LabelPresetResolver() {
	}

	static float interpolateAnchorPx(int[] distances, int[] sizes, double d) {
		if (distances == null || sizes == null || distances.length == 0 || distances.length != sizes.length) {
			return Float.NaN;
		}
		if (d <= distances[0]) return sizes[0];
		int last = distances.length - 1;
		if (d >= distances[last]) return sizes[last];
		for (int i = 0; i < last; i++) {
			if (distances[i] <= d && d <= distances[i + 1]) {
				double logLo = Math.log(Math.max(0.01, distances[i]));
				double logHi = Math.log(Math.max(0.01, distances[i + 1]));
				double logD = Math.log(Math.max(0.01, d));
				double t = (logD - logLo) / Math.max(1e-9, logHi - logLo);
				return (float) (sizes[i] + t * (sizes[i + 1] - sizes[i]));
			}
		}
		return sizes[last];
	}

	/**
	 * Resolve which scale curve a waypoint should render with.
	 *
	 * <p>Critical ordering: we prefer the SOURCE PRESET's globals over the waypoint's stored globals.
	 * Reason: when a waypoint is bound via "use preset", it gets a COPY of the preset's globals saved
	 * on itself. If the preset's curve later changes (e.g. shipping retune), the waypoint's stored
	 * copy is stale. By reading the preset directly, curve updates propagate to all bound waypoints.
	 * Per-waypoint composition/color overrides aren't affected — those live elsewhere.
	 */
	static LabelPresetStore.CurveParams effectiveCurveFor(com.wwaypoints.client.Waypoint waypoint, com.wwaypoints.client.ModConfig cfg) {
		var received = ReceivedLabelAppearanceService.resolve(waypoint, cfg);
		LabelGlobals g = received != null ? received.globals() : null;
		ModConfig.HopliteAppearance special = specialAppearanceFor(waypoint, cfg);
		if (g == null && special != null && special.labelGlobals != null && (waypoint == null || !waypoint.hasLabelGlobals())) {
			g = special.labelGlobals;
		}
		if (g == null && waypoint != null && waypoint.hasSourcePresetId()) {
			g = LabelPresetStore.getGlobalsForPresetId(waypoint.getSourcePresetId());
		}
		if (g == null && waypoint != null && waypoint.hasLabelGlobals()) {
			g = waypoint.getLabelGlobals();
		}
		if (g == null) {
			g = defaultGlobalsForWaypoint(waypoint, cfg);
		}
		if (g != null) {
			return new LabelPresetStore.CurveParams(g.scaleExp, g.scaleRefDistance, g.scaleMinPx, g.scaleMaxPx, g.scaleSizeAdaptStrength, g.scaleNearClamp,
				g.scaleAnchorDistances, g.scaleAnchorSizes);
		}
		if (cfg != null) {
			return new LabelPresetStore.CurveParams(cfg.waypointScaleExponent, cfg.labelScaleRefDistance, cfg.labelIconMinPx, cfg.labelIconMaxPx, cfg.labelSizeAdaptStrength, cfg.labelScaleNearClamp, null, null);
		}
		return new LabelPresetStore.CurveParams(0.30, 5.0, 4, 26, 0.0, false, null, null);
	}

	static LabelComposition effectiveComposition(com.wwaypoints.client.Waypoint waypoint, com.wwaypoints.client.ModConfig cfg) {
		var received = ReceivedLabelAppearanceService.resolve(waypoint, cfg);
		return received != null ? received.composition() : storedComposition(waypoint, cfg);
	}

	/** Canonical appearance for persistence and transport, before receiver-only interpretation. */
	public static LabelComposition storedComposition(Waypoint waypoint, ModConfig cfg) {
		if (waypoint != null && waypoint.hasLabelComposition()) {
			return waypoint.getLabelComposition();
		}
		ModConfig.HopliteAppearance special = specialAppearanceFor(waypoint, cfg);
		if (special != null && special.labelComposition != null) {
			return special.labelComposition;
		}
		if (waypoint != null && waypoint.hasSourcePresetId()) {
			LabelComposition preset = LabelPresetStore.getCompositionForPresetId(waypoint.getSourcePresetId());
			if (preset != null) {
				return preset;
			}
		}
		LabelComposition defaultPreset = defaultCompositionForWaypoint(waypoint, cfg);
		if (defaultPreset != null) {
			return defaultPreset;
		}
		return cfg != null ? cfg.defaultLabelComposition : null;
	}

	static LabelGlobals effectiveGlobals(com.wwaypoints.client.Waypoint waypoint) {
		var received = ReceivedLabelAppearanceService.resolve(waypoint, WaypointsClient.getConfig());
		return received != null ? received.globals() : storedGlobals(waypoint);
	}

	/** Canonical globals must never contain another recipient's display preference. */
	public static LabelGlobals storedGlobals(Waypoint waypoint) {
		if (waypoint != null && waypoint.hasLabelGlobals()) {
			return waypoint.getLabelGlobals();
		}
		ModConfig.HopliteAppearance special = specialAppearanceFor(waypoint, WaypointsClient.getConfig());
		if (special != null && special.labelGlobals != null) {
			return special.labelGlobals;
		}
		if (waypoint != null && waypoint.hasSourcePresetId()) {
			return LabelPresetStore.getGlobalsForPresetId(waypoint.getSourcePresetId());
		}
		ModConfig cfg = WaypointsClient.getConfig();
		LabelGlobals defaultPresetGlobals = defaultGlobalsForWaypoint(waypoint, cfg);
		if (defaultPresetGlobals != null) {
			return defaultPresetGlobals;
		}
		return null;
	}

	static LabelComposition defaultCompositionForWaypoint(Waypoint waypoint, ModConfig cfg) {
		String presetId = defaultPresetIdForWaypoint(waypoint, cfg);
		return presetId != null ? LabelPresetStore.getCompositionForPresetId(presetId) : null;
	}

	static LabelGlobals defaultGlobalsForWaypoint(Waypoint waypoint, ModConfig cfg) {
		String presetId = defaultPresetIdForWaypoint(waypoint, cfg);
		return presetId != null ? LabelPresetStore.getGlobalsForPresetId(presetId) : null;
	}

	static String defaultPresetIdForWaypoint(Waypoint waypoint, ModConfig cfg) {
		if (waypoint == null || cfg == null || waypoint.getType() == Waypoint.Type.FOLDER) {
			return null;
		}
		if (specialAppearanceFor(waypoint, cfg) != null) {
			return null;
		}
		ModConfig.TypeDefaults defaults = switch (waypoint.getType()) {
			case CLUMP -> cfg.clumpDefaults;
			case GROUP -> cfg.groupDefaults;
			default -> cfg.singleWaypointDefaults;
		};
		String presetId = defaults != null ? defaults.defaultLabelPresetId : null;
		if (presetId == null || presetId.isBlank() || LabelPresetStore.findById(presetId) == null) {
			return null;
		}
		return presetId;
	}

	static ModConfig.HopliteAppearance specialAppearanceFor(Waypoint waypoint, ModConfig cfg) {
		if (waypoint == null || cfg == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return null;
		}
		if (waypoint.isDeathWaypoint()) {
			return cfg.deathWaypointAppearance;
		}
		if (waypoint.isAutoSupplyDrop()) {
			return cfg.hopliteSupplyDropAppearance;
		}
		if (waypoint.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(waypoint)) {
			return cfg.hopliteAutoPickAppearance;
		}
		return null;
	}

}
