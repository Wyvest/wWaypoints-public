package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.WwConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class LabelGlobals {
	public int formatVersion = 1;
	public float totalScale = 1.0f;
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

	public static LabelGlobals fromConfig(WwConfig cfg) {
		LabelGlobals g = new LabelGlobals();
		if (cfg == null) {
			return g;
		}
		g.totalScale = cfg.iconScale;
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
		return g;
	}

	public void applyToConfig(WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		cfg.iconScale = totalScale;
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
	}

	public static LabelGlobals copy(LabelGlobals src) {
		if (src == null) {
			return null;
		}
		LabelGlobals g = new LabelGlobals();
		g.formatVersion = src.formatVersion;
		g.totalScale = src.totalScale;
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
		return g;
	}

	public static boolean equals(LabelGlobals a, LabelGlobals b) {
		if (a == b) return true;
		if (a == null || b == null) return false;
		return Float.compare(a.totalScale, b.totalScale) == 0
			&& Float.compare(a.labelEyeOffset, b.labelEyeOffset) == 0
			&& a.showDistance == b.showDistance
			&& a.alwaysShowDistance == b.alwaysShowDistance
			&& java.util.Objects.equals(a.labelFadeStartBlocks, b.labelFadeStartBlocks)
			&& java.util.Objects.equals(a.labelFadeEndBlocks, b.labelFadeEndBlocks)
			&& a.colorLabels == b.colorLabels
			&& java.util.Objects.equals(a.textShadow, b.textShadow)
			&& a.textShadowOpacityPercent == b.textShadowOpacityPercent
			&& Float.compare(a.textShadowDarkenMul, b.textShadowDarkenMul) == 0
			&& a.previewColorRgb == b.previewColorRgb;
	}
}
