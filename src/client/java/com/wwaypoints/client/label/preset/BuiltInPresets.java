package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.TextElement;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Factory definitions for the built-in label presets.
 *
 * <p>Three size-tiered defaults ship in My Presets on a clean install:
 * <ul>
 *   <li>{@code default.small} — compact text label, small totalScale</li>
 *   <li>{@code default.medium} — normal text label, baseline totalScale</li>
 *   <li>{@code default.big} — large text label, oversized totalScale</li>
 * </ul>
 *
 * <p>All three share the same composition (waypoint name + distance, default text style) and
 * differ only in {@code LabelGlobals.totalScale}. Fade range is 0/0 so labels don't fade out
 * at close range — that's what the size-adaptive scale curve is for.
 */
@Environment(EnvType.CLIENT)
public final class BuiltInPresets {
	public record Definition(
		String builtInId,
		String displayName,
		java.util.function.Supplier<LabelComposition> factory,
		java.util.function.Supplier<LabelGlobals> globalsFactory
	) {}

	private static final java.util.List<Definition> DEFINITIONS = java.util.List.of(
		// Anchor-based: each preset stores (distance, target_px) at 7 log-spaced distances.
		// Renderer interpolates between adjacent anchors in log-distance space.
		// Defaults come straight from user-exported /wwscale data points.
		// User-tuned shipping defaults. Anchors at 1m, 5m, 20m, 100m, 1k, 10k, 100k.
		new Definition("default.small",  "Small",  BuiltInPresets::buildTextComposition,
			() -> buildGlobalsAnchored(1.0f, new int[]{66, 52, 42, 35, 32, 24, 24})),
		new Definition("default.medium", "Medium", BuiltInPresets::buildTextComposition,
			() -> buildGlobalsAnchored(1.0f, new int[]{50, 19, 11,  7,  7,  6,  6})),
		new Definition("default.big",    "Big",    BuiltInPresets::buildTextComposition,
			() -> buildGlobalsAnchored(1.0f, new int[]{56, 17,  9,  7,  5,  5,  5}))
	);

	/** Built-in IDs that get auto-installed into My Presets on a fresh install. */
	public static final java.util.List<String> DEFAULT_INSTALLED = java.util.List.of("default.small", "default.medium", "default.big");

	/** Built-in IDs that are NO LONGER shipped — used for one-time migration cleanup. */
	public static final java.util.List<String> RETIRED_BUILTIN_IDS = java.util.List.of("default.text", "default.icon", "default.xaero");

	private BuiltInPresets() {
	}

	public static java.util.List<Definition> all() {
		return DEFINITIONS;
	}

	public static Map<String, Definition> byId() {
		Map<String, Definition> m = new LinkedHashMap<>();
		for (Definition d : DEFINITIONS) m.put(d.builtInId(), d);
		return m;
	}

	public static Definition find(String builtInId) {
		if (builtInId == null) return null;
		for (Definition d : DEFINITIONS) {
			if (builtInId.equals(d.builtInId())) return d;
		}
		return null;
	}

	public static LabelComposition compositionFor(String builtInId) {
		Definition d = find(builtInId);
		return d != null ? d.factory().get() : null;
	}

	public static LabelGlobals globalsFor(String builtInId) {
		Definition d = find(builtInId);
		return d != null ? d.globalsFactory().get() : null;
	}

	// -- Factories ----------------------------------------------------------

	private static LabelGlobals buildGlobalsAnchored(float totalScale, int[] anchorSizes) {
		LabelGlobals g = new LabelGlobals();
		g.totalScale = totalScale;
		g.labelEyeOffset = 2.5f;
		g.showDistance = true;
		g.alwaysShowDistance = true;
		g.colorLabels = false;
		g.textShadow = true;
		g.textShadowOpacityPercent = 70;
		g.labelFadeStartBlocks = 0.0f;
		g.labelFadeEndBlocks = 0.0f;
		g.scaleAnchorDistances = LabelGlobals.DEFAULT_ANCHOR_DISTANCES.clone();
		g.scaleAnchorSizes = anchorSizes.clone();
		return g;
	}

	private static LabelGlobals buildGlobals(float totalScale, double scaleExp, double scaleRefDistance, int scaleMaxPx, int scaleMinPx) {
		LabelGlobals g = new LabelGlobals();
		g.totalScale = totalScale;
		g.labelEyeOffset = 2.5f;
		g.showDistance = true;
		g.alwaysShowDistance = true;
		g.colorLabels = false;
		g.textShadow = true;
		g.textShadowOpacityPercent = 70;
		g.labelFadeStartBlocks = 0.0f;
		g.labelFadeEndBlocks = 0.0f;
		// Per-preset scale curve (tuned from /wwscale data points).
		g.scaleExp = scaleExp;
		g.scaleRefDistance = scaleRefDistance;
		g.scaleMaxPx = scaleMaxPx;
		g.scaleMinPx = scaleMinPx;
		g.scaleSizeAdaptStrength = 0.0;
		g.scaleNearClamp = false;
		return g;
	}

	private static LabelComposition buildTextComposition() {
		LabelComposition c = new LabelComposition();
		TextElement text = new TextElement();
		text.visible = true;
		text.source = TextElement.Source.WAYPOINT_NAME;
		text.style.opacityPercent = 50;
		text.style.paddingPercent = 10;
		text.style.backgroundEnabled = true;
		text.style.shadowEnabled = true;
		text.style.shadowOpacityPercent = 70;
		c.text = text;
		DistanceElement dist = new DistanceElement();
		dist.visible = true;
		dist.alwaysShow = true;
		dist.style.opacityPercent = 50;
		dist.style.paddingPercent = 10;
		dist.style.backgroundEnabled = true;
		dist.style.shadowEnabled = true;
		dist.style.shadowOpacityPercent = 70;
		c.distance = dist;
		c.layerOrder.clear();
		c.layerOrder.add("text");
		c.layerOrder.add("distance");
		return c;
	}
}
