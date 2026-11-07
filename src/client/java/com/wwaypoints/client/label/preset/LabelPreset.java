package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.ModConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * A saved label composition that can be applied to one or more waypoints.
 * Preset identity is the {@link #id} (stable UUID); names may collide and may be renamed.
 * Presets copied from built-ins carry a non-null {@link #builtInId} so shipping defaults can be restored.
 */
@Environment(EnvType.CLIENT)
public final class LabelPreset {
	public String id;
	public String name;
	public String builtInId;
	/** Built-in this preset was originally created from, if known. */
	public String originBuiltInId;
	/** Preset id this preset was originally copied from, if known. */
	public String originPresetId;
	public LabelComposition composition;
	public LabelGlobals globals;
	/** Snapshot used by Reset Preset so saved edits can still return to the original source. */
	public LabelComposition originComposition;
	public LabelGlobals originGlobals;
	public int formatVersion = 1;
	public long createdAtMs;
	public long lastModifiedMs;
	/** Whether this preset should appear in regular preset pickers. The library always shows it. */
	public boolean visibleInLists = true;
	/** Whether applying this preset should keep the waypoint block render enabled. */
	public boolean blockRender = true;
	/** Store-owned preset used for block-only quick creation. */
	public boolean blockOnly = false;
	public boolean blockThroughWalls = false;
	public int outlineOpacityPercent = -1;
	public int fillOpacityPercent = -1;
	public Float outlineThickness = null;
	public ModConfig.DefaultColorRule colorRule = ModConfig.DefaultColorRule.RANDOM;
	public int fixedColorRgb = 0xFFFFFF;
	/** Starting color policy for the independent Color reset; absent in older saves. */
	public ModConfig.DefaultColorRule originColorRule;
	public Integer originFixedColorRgb;

	public LabelPreset() {
	}

	public LabelPreset(String id, String name, String builtInId, LabelComposition composition) {
		this(id, name, builtInId, composition, new LabelGlobals());
	}

	public LabelPreset(String id, String name, String builtInId, LabelComposition composition, LabelGlobals globals) {
		this.id = id;
		this.name = name;
		this.builtInId = builtInId;
		this.composition = composition;
		this.globals = globals != null ? globals : new LabelGlobals();
		long now = System.currentTimeMillis();
		this.createdAtMs = now;
		this.lastModifiedMs = now;
	}

	public boolean isBuiltIn() {
		return builtInId != null && !builtInId.isBlank();
	}
}
