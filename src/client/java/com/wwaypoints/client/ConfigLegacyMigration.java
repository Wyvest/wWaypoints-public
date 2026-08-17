package com.wwaypoints.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Applies compatibility migrations for settings written by older wWaypoints releases. */
final class ConfigLegacyMigration {
	private ConfigLegacyMigration() {
	}

	static boolean apply(JsonElement root, ModConfig cfg) {
		if (cfg == null || root == null || !root.isJsonObject()) {
			return false;
		}
		JsonObject obj = root.getAsJsonObject();
		boolean shouldSave = applyLegacyGeneralDefaults(obj, cfg);
		shouldSave |= applyLegacyWaypointDefaults(obj, cfg);
		shouldSave |= applyLegacyHideWaypointCycle(obj, cfg);
		shouldSave |= ConfigStorage.sanitizeColorRules(cfg);
		ConfigStorage.sanitizeNewFields(cfg);
		shouldSave |= captureLegacyFovBaseline(obj, cfg);
		migrateLegacyLabelLayout(obj, cfg);
		migrateLegacyWorldMarkerMode(obj, cfg);
		return shouldSave;
	}

	private static boolean applyLegacyGeneralDefaults(JsonObject obj, ModConfig cfg) {
		boolean shouldSave = false;
		// Migration: Random Colors boolean -> RandomColorsMode enum.
		if (!obj.has("randomColorsMode")) {
			if (obj.has("randomColors")) {
				try {
					boolean enabled = obj.get("randomColors").getAsBoolean();
					cfg.randomColorsMode = enabled ? ModConfig.RandomColorsMode.ON : ModConfig.RandomColorsMode.OFF;
				} catch (Exception ignored) {
				}
			} else if (cfg.randomColorsMode == null) {
				cfg.randomColorsMode = ModConfig.RandomColorsMode.ON;
			}
		}

		// Default: showDistance should be ON for new installs, but preserve explicit user choice.
		if (!obj.has("showDistance")) {
			cfg.showDistance = true;
		}
		if (!obj.has("alwaysShowDistance")) {
			cfg.alwaysShowDistance = true;
			shouldSave = true;
		}

		// New UI settings: if missing, apply defaults.
		if (!obj.has("menuBackgroundDarknessPercent")) {
			cfg.menuBackgroundDarknessPercent = 50;
			shouldSave = true;
		}
		if (migrateToggleSneakOptions(obj, cfg)) {
			shouldSave = true;
		}
		// menuBackgroundBlur removed in 0.3.0-dev; ignore if present.

		if (!obj.has("hopliteEnabled")) {
			cfg.hopliteEnabled = true;
			shouldSave = true;
		}
		if (!obj.has("fillOpacityPercent") || cfg.fillOpacityPercent == 25) {
			cfg.fillOpacityPercent = 10;
			shouldSave = true;
		}
		if (!obj.has("useBlockModel")) {
			cfg.useBlockModel = true;
			shouldSave = true;
		}

		// Migration: Hoplite auto-pick icon switched from wooden pickaxe to a custom icon.
		if (cfg.hopliteAutoPickAppearance != null && "minecraft:wooden_pickaxe".equals(cfg.hopliteAutoPickAppearance.iconId)) {
			cfg.hopliteAutoPickAppearance.iconId = WaypointIcons.AUTOPICK_ICON_ID;
			shouldSave = true;
		}
		return shouldSave;
	}

	private static boolean migrateToggleSneakOptions(JsonObject obj, ModConfig cfg) {
		if (cfg == null) {
			return false;
		}
		boolean changed = false;
		boolean legacyEnabled = true;
		if (obj.has("toggleSneakImprovements")) {
			try {
				legacyEnabled = obj.get("toggleSneakImprovements").getAsBoolean();
			} catch (Exception ignored) {
			}
		}
		if (!obj.has("toggleSneakStaySneakedInContainers") || cfg.toggleSneakStaySneakedInContainers == null) {
			cfg.toggleSneakStaySneakedInContainers = legacyEnabled;
			changed = true;
		}
		if (!obj.has("toggleSneakBetterInteractions") || cfg.toggleSneakBetterInteractions == null) {
			cfg.toggleSneakBetterInteractions = legacyEnabled;
			changed = true;
		}
		return changed;
	}

	private static boolean applyLegacyWaypointDefaults(JsonObject obj, ModConfig cfg) {
		boolean shouldSave = false;
		// Migration: pre-defaults configs -> Defaults page structs.
		if (!obj.has("singleWaypointDefaults")) {
			ModConfig.TypeDefaults d = new ModConfig.TypeDefaults();
			Waypoint.LabelType lt = cfg.defaultLabelType != null ? cfg.defaultLabelType : Waypoint.LabelType.INITIAL;
			d.displayMode = (lt == Waypoint.LabelType.NONE) ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
			d.labelType = (lt == Waypoint.LabelType.NONE) ? Waypoint.LabelType.INITIAL : lt;
			d.showDistance = cfg.showDistance;
			d.blockThroughWalls = cfg.renderThroughWalls;
			ModConfig.RandomColorsMode rcm = cfg.randomColorsMode != null ? cfg.randomColorsMode : ModConfig.RandomColorsMode.ON;
			d.colorRule = (rcm == ModConfig.RandomColorsMode.OFF) ? ModConfig.DefaultColorRule.FIXED : ModConfig.DefaultColorRule.RANDOM;
			d.fixedColorRgb = 0xFFFFFF;
			cfg.singleWaypointDefaults = d;
			shouldSave = true;
		}
		if (!obj.has("clumpDefaults")) {
			ModConfig.TypeDefaults d = new ModConfig.TypeDefaults();
			d.displayMode = Waypoint.DisplayMode.BOTH;
			d.labelType = Waypoint.LabelType.INITIAL;
			d.showDistance = cfg.showDistance;
			d.blockThroughWalls = cfg.renderThroughWalls;
			ModConfig.RandomColorsMode rcm = cfg.randomColorsMode != null ? cfg.randomColorsMode : ModConfig.RandomColorsMode.ON;
			d.colorRule = (rcm == ModConfig.RandomColorsMode.OFF) ? ModConfig.DefaultColorRule.FIXED : ModConfig.DefaultColorRule.RANDOM;
			d.fixedColorRgb = 0xAAAAAA;
			cfg.clumpDefaults = d;
			shouldSave = true;
		}
		if (!obj.has("groupDefaults")) {
			ModConfig.TypeDefaults d = new ModConfig.TypeDefaults();
			d.displayMode = Waypoint.DisplayMode.LABEL_ONLY;
			d.labelType = Waypoint.LabelType.TEXT;
			d.showDistance = cfg.showDistance;
			d.blockThroughWalls = cfg.renderThroughWalls;
			d.colorRule = ModConfig.DefaultColorRule.RANDOM;
			cfg.groupDefaults = d;
			shouldSave = true;
		}
		if (!obj.has("defaultsMode")) {
			cfg.defaultsMode = ModConfig.DefaultsMode.UNIFIED;
			shouldSave = true;
		} else if (cfg.defaultsMode == null) {
			cfg.defaultsMode = ModConfig.DefaultsMode.UNIFIED;
			shouldSave = true;
		}
		if (cfg.defaultsMode != ModConfig.DefaultsMode.UNIFIED) {
			cfg.defaultsMode = ModConfig.DefaultsMode.UNIFIED;
			shouldSave = true;
		}
		if (ConfigStorage.migrateHiddenLabelDefault(cfg.singleWaypointDefaults)) shouldSave = true;
		if (ConfigStorage.migrateHiddenLabelDefault(cfg.clumpDefaults)) shouldSave = true;
		if (ConfigStorage.migrateHiddenLabelDefault(cfg.groupDefaults)) shouldSave = true;
		if (cfg.singleWaypointDefaults != null) {
			if (ConfigStorage.defaultsDiffer(cfg.singleWaypointDefaults, cfg.clumpDefaults, cfg.groupDefaults)) {
				shouldSave = true;
			}
			cfg.clumpDefaults.copyFrom(cfg.singleWaypointDefaults);
			cfg.groupDefaults.copyFrom(cfg.singleWaypointDefaults);
		}
		if (!obj.has("perWaypointEditor") || cfg.perWaypointEditor == null) {
			cfg.perWaypointEditor = new ModConfig.PerWaypointEditorCustomization();
			shouldSave = true;
		} else if (cfg.perWaypointEditor.quickLabelFadeRange == null) {
			cfg.perWaypointEditor.quickLabelFadeRange = false;
			shouldSave = true;
		}
		return shouldSave;
	}

	private static boolean applyLegacyHideWaypointCycle(JsonObject obj, ModConfig cfg) {
		if (cfg == null) {
			return false;
		}
		if (!obj.has("hideWaypointCycleThresholds")) {
			cfg.hideWaypointCycleThresholds = HideWaypointCycle.fromLegacyThreshold(cfg.hideWaypointsDistanceThreshold);
			return true;
		}
		return false;
	}

	private static boolean captureLegacyFovBaseline(JsonObject obj, ModConfig cfg) {
		// Zoom With FOV baseline: if Zoom With FOV is already ON but baseline is missing (older configs),
		// capture the user's normal FOV setting once and persist it.
		if (cfg.ignoreFov && !obj.has("ignoreFovBaselineDeg")) {
			try {
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
				if (mc != null && mc.options != null) {
					float v = (float) mc.options.fov().get();
					if (Float.isFinite(v)) {
						cfg.ignoreFovBaselineDeg = v;
						return true;
					}
				}
			} catch (Throwable ignored) {
			}
		}
		return false;
	}

	private static void migrateLegacyLabelLayout(JsonObject obj, ModConfig cfg) {
		// Migration: older configs stored label sizing in debugLabel fields. If the new field is missing, carry it over.
		// Migration: older configs used a "labelSizePixels" scalar. Map it into iconScale if iconScale is missing.
		if (!obj.has("iconScale")) {
			Float sizePx = null;
			if (obj.has("labelSizePixels")) {
				try {
					sizePx = obj.get("labelSizePixels").getAsFloat();
				} catch (Exception ignored) {
				}
			}
			if (sizePx == null && obj.has("debugLabelIconSizePixels")) {
				try {
					sizePx = obj.get("debugLabelIconSizePixels").getAsFloat();
				} catch (Exception ignored) {
				}
			}
			if (sizePx != null && sizePx > 0.0f) {
				cfg.iconScale = Math.max(0.5f, Math.min(5.0f, sizePx / 31.0f));
			}
		}
		if (!obj.has("labelBgPad") && obj.has("debugLabelBgPad")) {
			try {
				cfg.labelBgPad = Math.max(0.0f, obj.get("debugLabelBgPad").getAsFloat());
			} catch (Exception ignored) {
			}
		}
		if (!obj.has("labelEyeOffset") && obj.has("debugLabelEyeOffset")) {
			try {
				cfg.labelEyeOffset = obj.get("debugLabelEyeOffset").getAsFloat();
			} catch (Exception ignored) {
			}
		}
		if (!obj.has("labelOpacityPercent") && obj.has("debugLabelBgOpacity")) {
			try {
				cfg.labelOpacityPercent = ConfigStorage.alphaToPercent(obj.get("debugLabelBgOpacity").getAsInt());
			} catch (Exception ignored) {
			}
		}

		// 0.0.5+: label layout changed to dynamic rectangles. If upgrading from older configs, tighten padding defaults
		// (users can still increase it in Stylist).
		boolean upgradingToDynamicLabelLayout = !obj.has("labelContentScale") && !obj.has("distanceContentScale");
		if (upgradingToDynamicLabelLayout) {
			try {
				if (obj.has("labelBgPad")) {
					float pad = obj.get("labelBgPad").getAsFloat();
					if (pad >= 6.0f) {
						cfg.labelBgPad = 1.0f;
					}
				}
			} catch (Exception ignored) {
			}
		}
	}

	private static void migrateLegacyWorldMarkerMode(JsonObject obj, ModConfig cfg) {
		// Legacy: worldMarkersEnabled boolean (replaced by waypointRenderMode).
		if (cfg.waypointRenderMode == null && obj.has("worldMarkersEnabled")) {
			try {
				boolean enabled = obj.get("worldMarkersEnabled").getAsBoolean();
				cfg.waypointRenderMode = enabled ? ModConfig.WaypointRenderMode.ALL : ModConfig.WaypointRenderMode.NONE;
			} catch (Exception ignored) {
			}
		}
	}

}
