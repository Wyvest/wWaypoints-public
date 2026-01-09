package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.List;

public class WwConfig {
	public enum WaypointRenderMode {
		ALL,
		LABELS_ONLY,
		BLOCKS_ONLY,
		NONE
	}

	public enum TrapRenderMode {
		OUTLINE,
		FILLED
	}

	public enum LabelStyle {
		TEXT,
		ICON
	}

	public enum LabelBillboardMode {
		CAMERA,
		FIXED
	}

	public enum LabelItemTransform {
		GUI,
		FIXED,
		GROUND
	}

	/**
	 * Legacy config field (no longer user-configurable via UI).
	 * Rendering uses a very large hard cap in {@link com.wwaypoints.client.WaypointWorldRenderer} for sanity/perf.
	 */
	public double maxWaypointRenderDistance = 16384.0;
	public double maxTrapRenderDistance = 128.0;
	public int trapRevealRadius = 32;
	public boolean trapInternalsOnlyInsideReveal = true;
	public TrapRenderMode trapRenderMode = TrapRenderMode.OUTLINE;
	public float trapOpacity = 0.35f;

	public WaypointRenderMode waypointRenderMode = null;
	public boolean renderThroughWalls = false;

	public LabelStyle labelStyle = LabelStyle.TEXT;
	public boolean colorLabels = false;

	/** Default label type for newly created waypoints. */
	public Waypoint.LabelType defaultLabelType = Waypoint.LabelType.INITIAL;
	/** Default icon label mode for newly created waypoints. */
	public Waypoint.IconLabelMode defaultIconLabelMode = Waypoint.IconLabelMode.BLOCK;

	/** Pinned block icons for the icon picker UI (item ids, e.g. "minecraft:grass_block"). */
	public List<String> pinnedBlockIcons = new ArrayList<>();

	/** 0-100; label background opacity */
	public int labelOpacityPercent = 50;
	/** Label background padding in pixels */
	public float labelBgPad = 2.0f;
	/** Scale multiplier for main label content (text/icon) inside the label box. */
	public float labelContentScale = 1.15f;
	/** Scale multiplier for distance text inside the distance box. */
	public float distanceContentScale = 0.60f;
	/** Label height above waypoint, in blocks */
	public float labelEyeOffset = 2.6000001f;
	/** Group member render distance cutoff, in blocks */
	public float groupCollapseDistance = 32.0f;

	/** When enabled, labels show distance below the label (e.g. "1.0K"). */
	public boolean showDistance = true;

	/**
	 * When the Hide Waypoints keybind is active, only render waypoints within this many blocks.
	 * 0 = hide everything.
	 */
	public int hideWaypointsDistanceThreshold = 0;

	/**
	 * When enabled and you are sneaking, waypoint hotkeys act on the targeted block position instead of the block below your feet.
	 */
	public boolean sneakTargetedBlockInteractions = true;

	/** When creating a new clump, set its "Edit Clump" state (open/closed) to this value. */
	public boolean clumpEditDefault = true;

	public enum RandomColorsMode {
		OFF,
		ON,
		CLUMPS_ONLY
	}

	/** Controls how colors are chosen for newly created waypoints/clumps. */
	public RandomColorsMode randomColorsMode = RandomColorsMode.ON;

	/** Saved preview color from Label Stylist (0xRRGGBB). -1 means unset (use white). */
	public int labelStylistPreviewColorRgb = -1;

	/**
	 * When enabled, waypoint-related screens ignore Minecraft's GUI scale and use the configured scale instead.
	 * Default OFF: screens follow Minecraft's GUI scale.
	 */
	public boolean ignoreMinecraftGuiScale = true;
	/**
	 * Desired GUI scale to use for waypoint screens when {@link #ignoreMinecraftGuiScale} is ON.
	 * Range: 1 - 5 (smaller = more screen space).
	 */
	public float waypointMenuGuiScale = 2.0f;

	/** Hoplite: auto-create a temporary waypoint from "supply drop" chat messages. */
	public boolean hopliteAutoSupplyDropWaypoints = true;

	/** Hoplite: Trapper Auto Pickaxe creates/updates a waypoint at the mining endpoint. */
	public boolean hopliteAutoPickCreatesWaypoint = true;

	/** When ON, dying creates a temporary waypoint at your death location. */
	public boolean deathWaypoints = false;

	/** When ON (default), placing a sign opens the sign editor GUI. */
	public boolean signGuiPopup = true;

	/**
	 * When ON, enables toggle-sneak improvements such as preserving toggle-sneak while screens are open and
	 * improved right click interactions while toggle-sneaking.
	 */
	public boolean toggleSneakImprovements = true;

	/**
	 * Vanilla behavior: effects given with hideParticles=true also hide their HUD icon.
	 * When ON (default), always show effect icons on the HUD regardless of hideParticles.
	 */
	public boolean showHiddenPotionEffectsOnHud = true;
	/**
	 * Fade out waypoints/labels when you're very close.
	 * Value is the distance (blocks) where fade starts; at 0 blocks it's fully invisible.
	 */
	public float waypointFadeOutRange = 1.5f;

	/** Fade out labels when within this many blocks (fully invisible at this range). */
	public float labelFadeOutRange = 1.0f;

	/** Controls how aggressively waypoint visuals shrink with distance. */
	public double waypointScaleExponent = 0.25;

	/**
	 * When enabled, waypoint label scaling ignores in-session FOV changes (e.g., zoom mods) so waypoints can be zoomed.
	 * Default OFF: behavior follows current FOV.
	 */
	public boolean ignoreFov = false;
	/** Baseline FOV (degrees) used when {@link #ignoreFov} is ON. */
	public float ignoreFovBaselineDeg = 70.0f;

	public enum HoldQuickbindMode {
		PRECISION,
		PAINT
	}

	/** Determines what happens when holding the Quick Waypoint keybind past the hold threshold. */
	public HoldQuickbindMode holdQuickbindMode = HoldQuickbindMode.PAINT;

	/** 0-100 */
	public int outlineOpacityPercent = 100;
	/** 0-100 */
	public int fillOpacityPercent = 25;

	/** Line width, in pixels-ish. */
	public float outlineThickness = 2.0f;

	/** Label icon scale multiplier. */
	public float iconScale = 1.0f;

	/** When enabled, render a drop shadow behind world label text. */
	public Boolean labelTextShadow = null;
	/** 0-100; shadow opacity relative to main text alpha. */
	public int labelTextShadowOpacityPercent = 70;
	/** Multiply RGB by this for colored-mode shadow. */
	public float labelTextShadowDarkenMul = 0.45f;

	// DEBUG LABELS (tuning for icon billboards)
	/** Unlocks advanced label-tuning controls; does not affect rendering. */
	public boolean debugLabels = false;
	public boolean debugLabelScaleWithDistance = true;
	public boolean debugLabelUseConjugateRotation = false;
	public LabelBillboardMode debugLabelBillboardMode = LabelBillboardMode.CAMERA;
	public LabelItemTransform debugLabelItemTransform = LabelItemTransform.GUI;
	public float debugLabelBaseScale = 0.0025f;
	public float debugLabelScaleMin = 0.0f;
	public float debugLabelScaleMax = 0.0f;
	public float debugLabelDistanceMin = 5.0f;
	public float debugLabelDistanceMax = 2048.0f;
	public float debugLabelDistanceExponent = 1.0f;
	public float debugLabelIconSizePixels = 16.0f;
	public int debugLabelBgOpacity = 140;
	public float debugLabelBgPad = 2.0f;
	public float debugLabelEyeOffset = 2.6000001f;
	public float debugLabelYawOffset = 0.0f;
	public float debugLabelPitchOffset = 0.0f;
	public int debugLabelOverlapFrontBgOpacity = 128;
	public float debugLabelOverlapFrontBgPad = 0.0f;
	public int debugLabelOverlapBackBgOpacity = 87;
	public float debugLabelOverlapBackScale = 0.88f;
	public int debugLabelOverlapBackDimAlpha = 66;
}
