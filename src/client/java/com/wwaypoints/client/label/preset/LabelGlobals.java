package com.wwaypoints.client.label.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.wwaypoints.client.ModConfig;
import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class LabelGlobals {
	private static final Gson GSON = new GsonBuilder().serializeNulls().create();
	public int formatVersion = 1;
	public float totalScale = 1.0f;
	public float labelContentScale = 1.0f;
	public float distanceContentScale = 1.0f;
	public float labelEyeOffset = 2.5f;
	public boolean showDistance = true;
	public boolean alwaysShowDistance = true;
	public Float labelFadeStartBlocks = null;
	public Float labelFadeEndBlocks = null;
	public boolean colorLabels = false;
	public Boolean textShadow = true;
	public int textShadowOpacityPercent = 70;
	public float textShadowDarkenMul = 0.30f;
	public int previewColorRgb = 0x4CA2FF;
	public boolean alwaysCenterHorizontally = true;
	public boolean centerWhenDone = true;
	// Per-preset scale curve (legacy — kept for back-compat with older configs).
	public double scaleExp = 0.30;
	public double scaleRefDistance = 5.0;
	public int scaleMaxPx = 32;
	public int scaleMinPx = 4;
	public double scaleSizeAdaptStrength = 0.0;
	public boolean scaleNearClamp = false;

	// Universal anchor-based scaling: define target size in pixels at specific distances. The
	// renderer interpolates between adjacent anchors in log-distance space. Each preset has its
	// own array so built-in presets can produce wildly different curves with the same engine.
	public static final int[] DEFAULT_ANCHOR_DISTANCES = new int[]{1, 5, 20, 100, 1000, 10000, 100000};
	public int[] scaleAnchorDistances = DEFAULT_ANCHOR_DISTANCES.clone();
	public int[] scaleAnchorSizes = new int[]{26, 18, 11, 7, 5, 4, 4};

	public static LabelGlobals fromConfig(ModConfig cfg) {
		LabelGlobals g = new LabelGlobals();
		if (cfg == null) {
			return g;
		}
		g.totalScale = cfg.iconScale;
		g.labelContentScale = cfg.labelContentScale;
		g.distanceContentScale = cfg.distanceContentScale;
		g.labelEyeOffset = cfg.labelEyeOffset;
		g.showDistance = cfg.showDistance;
		g.alwaysShowDistance = cfg.alwaysShowDistance;
		g.labelFadeStartBlocks = cfg.labelFadeStartBlocks;
		g.labelFadeEndBlocks = cfg.labelFadeEndBlocks;
		g.colorLabels = cfg.colorLabels;
		g.textShadow = cfg.labelTextShadow;
		g.textShadowOpacityPercent = cfg.labelTextShadowOpacityPercent;
		g.textShadowDarkenMul = cfg.labelTextShadowDarkenMul;
		g.previewColorRgb = cfg.labelStylistPreviewColorRgb;
		g.alwaysCenterHorizontally = cfg.labelStylistAlwaysCenterHorizontally;
		g.centerWhenDone = cfg.labelStylistCenterWhenDone;
		g.scaleExp = cfg.waypointScaleExponent;
		g.scaleRefDistance = cfg.labelScaleRefDistance;
		g.scaleMaxPx = cfg.labelIconMaxPx;
		g.scaleMinPx = cfg.labelIconMinPx;
		g.scaleSizeAdaptStrength = cfg.labelSizeAdaptStrength;
		g.scaleNearClamp = cfg.labelScaleNearClamp;
		return g;
	}

	public void applyToConfig(ModConfig cfg) {
		if (cfg == null) {
			return;
		}
		cfg.iconScale = totalScale;
		cfg.labelContentScale = labelContentScale;
		cfg.distanceContentScale = distanceContentScale;
		cfg.labelEyeOffset = labelEyeOffset;
		cfg.showDistance = showDistance;
		cfg.alwaysShowDistance = alwaysShowDistance;
		cfg.labelFadeStartBlocks = labelFadeStartBlocks;
		cfg.labelFadeEndBlocks = labelFadeEndBlocks;
		cfg.colorLabels = colorLabels;
		cfg.labelTextShadow = textShadow;
		cfg.labelTextShadowOpacityPercent = textShadowOpacityPercent;
		cfg.labelTextShadowDarkenMul = textShadowDarkenMul;
		cfg.labelStylistPreviewColorRgb = previewColorRgb;
		cfg.labelStylistAlwaysCenterHorizontally = alwaysCenterHorizontally;
		cfg.labelStylistCenterWhenDone = centerWhenDone;
		cfg.waypointScaleExponent = scaleExp;
		cfg.labelScaleRefDistance = scaleRefDistance;
		cfg.labelIconMaxPx = scaleMaxPx;
		cfg.labelIconMinPx = scaleMinPx;
		cfg.labelSizeAdaptStrength = scaleSizeAdaptStrength;
		cfg.labelScaleNearClamp = scaleNearClamp;
	}

	public static LabelGlobals copy(LabelGlobals src) {
		if (src == null) {
			return null;
		}
		LabelGlobals g = new LabelGlobals();
		g.formatVersion = src.formatVersion;
		g.totalScale = src.totalScale;
		g.labelContentScale = src.labelContentScale;
		g.distanceContentScale = src.distanceContentScale;
		g.labelEyeOffset = src.labelEyeOffset;
		g.showDistance = src.showDistance;
		g.alwaysShowDistance = src.alwaysShowDistance;
		g.labelFadeStartBlocks = src.labelFadeStartBlocks;
		g.labelFadeEndBlocks = src.labelFadeEndBlocks;
		g.colorLabels = src.colorLabels;
		g.textShadow = src.textShadow;
		g.textShadowOpacityPercent = src.textShadowOpacityPercent;
		g.textShadowDarkenMul = src.textShadowDarkenMul;
		g.previewColorRgb = src.previewColorRgb;
		g.alwaysCenterHorizontally = src.alwaysCenterHorizontally;
		g.centerWhenDone = src.centerWhenDone;
		g.scaleExp = src.scaleExp;
		g.scaleRefDistance = src.scaleRefDistance;
		g.scaleMaxPx = src.scaleMaxPx;
		g.scaleMinPx = src.scaleMinPx;
		g.scaleSizeAdaptStrength = src.scaleSizeAdaptStrength;
		g.scaleNearClamp = src.scaleNearClamp;
		g.scaleAnchorDistances = src.scaleAnchorDistances != null ? src.scaleAnchorDistances.clone() : DEFAULT_ANCHOR_DISTANCES.clone();
		g.scaleAnchorSizes = src.scaleAnchorSizes != null ? src.scaleAnchorSizes.clone() : new int[]{26, 18, 11, 7, 5, 4, 4};
		return g;
	}

	/** This draft with what someone else changed in {@code live} since {@code base}, except where the draft changed too. */
	public static LabelGlobals withOthersChanges(LabelGlobals draft, LabelGlobals base, LabelGlobals live) {
		JsonObject mine = GSON.toJsonTree(draft).getAsJsonObject();
		JsonObject before = GSON.toJsonTree(base).getAsJsonObject();
		JsonObject theirs = GSON.toJsonTree(live).getAsJsonObject();
		for (String key : theirs.keySet()) {
			if (mine.get(key).equals(before.get(key))) mine.add(key, theirs.get(key));
		}
		return GSON.fromJson(mine, LabelGlobals.class);
	}

	public static boolean equals(LabelGlobals a, LabelGlobals b) {
		if (a == b) return true;
		if (a == null || b == null) return false;
		return Float.compare(a.totalScale, b.totalScale) == 0
			&& Float.compare(a.labelContentScale, b.labelContentScale) == 0
			&& Float.compare(a.distanceContentScale, b.distanceContentScale) == 0
			&& Float.compare(a.labelEyeOffset, b.labelEyeOffset) == 0
			&& a.showDistance == b.showDistance
			&& a.alwaysShowDistance == b.alwaysShowDistance
			&& java.util.Objects.equals(a.labelFadeStartBlocks, b.labelFadeStartBlocks)
			&& java.util.Objects.equals(a.labelFadeEndBlocks, b.labelFadeEndBlocks)
			&& a.colorLabels == b.colorLabels
			&& java.util.Objects.equals(a.textShadow, b.textShadow)
			&& a.textShadowOpacityPercent == b.textShadowOpacityPercent
			&& Float.compare(a.textShadowDarkenMul, b.textShadowDarkenMul) == 0
			&& a.alwaysCenterHorizontally == b.alwaysCenterHorizontally
			&& a.centerWhenDone == b.centerWhenDone
			&& Double.compare(a.scaleExp, b.scaleExp) == 0
			&& Double.compare(a.scaleRefDistance, b.scaleRefDistance) == 0
			&& a.scaleMaxPx == b.scaleMaxPx
			&& a.scaleMinPx == b.scaleMinPx
			&& Double.compare(a.scaleSizeAdaptStrength, b.scaleSizeAdaptStrength) == 0
			&& a.scaleNearClamp == b.scaleNearClamp
			&& Arrays.equals(a.scaleAnchorDistances, b.scaleAnchorDistances)
			&& Arrays.equals(a.scaleAnchorSizes, b.scaleAnchorSizes);
	}
}
