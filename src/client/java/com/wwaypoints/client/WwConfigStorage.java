package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.label.compose.LabelCompositions;

import net.minecraft.util.Mth;

import java.util.LinkedHashSet;
import java.util.Arrays;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;

public class WwConfigStorage {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final float LABEL_EYE_OFFSET_MIN = 1.0f;
	private static final float LABEL_EYE_OFFSET_MAX = 3.0f;
	private static final double FIXED_WAYPOINT_SCALE_EXPONENT = 0.14;

	public static Path getPath() {
		return WwPaths.configDir().resolve("wwaypoints.json");
	}

	private static Path getLegacyPath() {
		return WwPaths.legacyConfigDir().resolve("wwaypoints.json");
	}

	private static void migrateLegacyConfigIfNeeded() {
		Path legacy = getLegacyPath();
		Path current = getPath();
		if (!Files.exists(current) && Files.exists(legacy)) {
			try {
				Files.createDirectories(current.getParent());
			} catch (IOException ignored) {
			}
			try {
				Files.copy(legacy, current, StandardCopyOption.COPY_ATTRIBUTES);
			} catch (IOException ignored) {
			}
			// Also migrate the backup if present so a broken new file can still recover.
			Path legacyBak = legacy.resolveSibling(legacy.getFileName().toString() + ".bak");
			Path currentBak = current.resolveSibling(current.getFileName().toString() + ".bak");
			if (Files.exists(legacyBak) && !Files.exists(currentBak)) {
				try {
					Files.copy(legacyBak, currentBak, StandardCopyOption.COPY_ATTRIBUTES);
				} catch (IOException ignored) {
				}
			}
		}
	}

	private static boolean defaultsDiffer(WwConfig.TypeDefaults single, WwConfig.TypeDefaults clump, WwConfig.TypeDefaults group) {
		return !defaultsEquivalent(single, clump) || !defaultsEquivalent(single, group);
	}

	private static boolean defaultsEquivalent(WwConfig.TypeDefaults a, WwConfig.TypeDefaults b) {
		if (a == b) return true;
		if (a == null || b == null) return false;
		return a.displayMode == b.displayMode
			&& a.labelType == b.labelType
			&& a.colorRule == b.colorRule
			&& a.fixedColorRgb == b.fixedColorRgb
			&& Objects.equals(a.iconId, b.iconId)
			&& Objects.equals(a.defaultLabelPresetId, b.defaultLabelPresetId)
			&& a.hiddenLabel == b.hiddenLabel
			&& a.showDistance == b.showDistance
			&& a.blockThroughWalls == b.blockThroughWalls
			&& a.outlineOpacityPercent == b.outlineOpacityPercent
			&& a.fillOpacityPercent == b.fillOpacityPercent
			&& Objects.equals(a.outlineThickness, b.outlineThickness)
			&& Objects.equals(a.iconScale, b.iconScale)
			&& Objects.equals(a.labelEyeOffset, b.labelEyeOffset)
			&& Objects.equals(a.labelFadeStartBlocks, b.labelFadeStartBlocks)
			&& Objects.equals(a.labelFadeEndBlocks, b.labelFadeEndBlocks);
	}

	private static void copyDefaultsInto(WwConfig.TypeDefaults src, WwConfig.TypeDefaults dst) {
		if (src == null || dst == null || src == dst) return;
		dst.displayMode = src.displayMode;
		dst.labelType = src.labelType;
		dst.colorRule = src.colorRule;
		dst.fixedColorRgb = src.fixedColorRgb;
		dst.iconId = src.iconId;
		dst.defaultLabelPresetId = src.defaultLabelPresetId;
		dst.hiddenLabel = src.hiddenLabel;
		dst.overrideLabelStylist = src.overrideLabelStylist;
		dst.showDistance = src.showDistance;
		dst.blockThroughWalls = src.blockThroughWalls;
		dst.extraOptions = src.extraOptions;
		dst.outlineOpacityPercent = src.outlineOpacityPercent;
		dst.fillOpacityPercent = src.fillOpacityPercent;
		dst.outlineThickness = src.outlineThickness;
		dst.iconScale = src.iconScale;
		dst.labelEyeOffset = src.labelEyeOffset;
		dst.labelFadeStartBlocks = src.labelFadeStartBlocks;
		dst.labelFadeEndBlocks = src.labelFadeEndBlocks;
	}

	private static boolean migrateHiddenLabelDefault(WwConfig.TypeDefaults d) {
		if (d == null) return false;
		boolean changed = false;
		if (d.displayMode == Waypoint.DisplayMode.BLOCK_ONLY || d.labelType == Waypoint.LabelType.NONE) {
			if (!d.hiddenLabel) changed = true;
			d.hiddenLabel = true;
		}
		if (d.displayMode != Waypoint.DisplayMode.BOTH) changed = true;
		d.displayMode = Waypoint.DisplayMode.BOTH;
		if (d.labelType == Waypoint.LabelType.NONE) {
			d.labelType = Waypoint.LabelType.INITIAL;
			changed = true;
		}
		return changed;
	}

	public static WwConfig load() {
		WwSaveMigration.ensureOldDataBackupIfNeeded();
		migrateLegacyConfigIfNeeded();
		Path path = getPath();
		if (!Files.exists(path)) {
			return createDefaultConfig();
		}
		try (BufferedReader reader = Files.newBufferedReader(path)) {
			JsonElement root = GSON.fromJson(reader, JsonElement.class);
			WwConfig loaded = root != null ? GSON.fromJson(root, WwConfig.class) : null;
			loaded = loaded != null ? loaded : new WwConfig();
			String beforeNormalize = GSON.toJson(loaded);
			captureSaveMigrationInputs(root, loaded);
			boolean shouldSave = applyLegacyFields(root, loaded);
			migrateLabelDefaults(loaded);
			applyUiScaleDefaultsFromSystem(root, loaded);
			if (markSaveMigrationApplied(loaded)) {
				shouldSave = true;
			}
			if (shouldSave || !beforeNormalize.equals(GSON.toJson(loaded))) {
				save(loaded);
			}
			return loaded;
		} catch (Exception e) {
			// Fallback to backup if present.
			Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
			if (Files.exists(bak)) {
				try (BufferedReader reader = Files.newBufferedReader(bak)) {
					JsonElement root = GSON.fromJson(reader, JsonElement.class);
					WwConfig loaded = root != null ? GSON.fromJson(root, WwConfig.class) : null;
					loaded = loaded != null ? loaded : new WwConfig();
					String beforeNormalize = GSON.toJson(loaded);
					captureSaveMigrationInputs(root, loaded);
					boolean shouldSave = applyLegacyFields(root, loaded);
					migrateLabelDefaults(loaded);
					applyUiScaleDefaultsFromSystem(root, loaded);
					if (markSaveMigrationApplied(loaded)) {
						shouldSave = true;
					}
					if (shouldSave || !beforeNormalize.equals(GSON.toJson(loaded))) {
						save(loaded);
					}
					return loaded;
				} catch (Exception ignored) {
				}
			}
			return new WwConfig();
		}
	}

	public static String toJson(WwConfig config) {
		return GSON.toJson(config != null ? config : new WwConfig());
	}

	public static String toSettingsJson(WwConfig config) {
		JsonObject root = new JsonObject();
		root.addProperty("formatVersion", 2);
		root.add("config", GSON.toJsonTree(config != null ? config : new WwConfig()));
		root.add("labelPresets", GSON.toJsonTree(LabelPresetStore.myPresets()));
		return GSON.toJson(root);
	}

	public static WwConfig fromJson(String json) {
		if (json == null || json.isBlank()) {
			return null;
		}
		JsonElement root;
		try {
			root = GSON.fromJson(json, JsonElement.class);
		} catch (Exception e) {
			return null;
		}
		if (root == null || !root.isJsonObject()) {
			return null;
		}
		JsonObject obj = root.getAsJsonObject();
		JsonElement cfgElement = obj.has("config") && obj.get("config").isJsonObject() ? obj.get("config") : root;
		WwConfig cfg = GSON.fromJson(cfgElement, WwConfig.class);
		if (cfg == null) {
			return null;
		}
		captureSaveMigrationInputs(cfgElement, cfg);
		applyLegacyFields(cfgElement, cfg);
		migrateLabelDefaults(cfg);
		applyUiScaleDefaultsFromSystem(cfgElement, cfg);
		markSaveMigrationApplied(cfg);
		if (obj.has("labelPresets") && obj.get("labelPresets").isJsonArray()) {
			LabelPreset[] presets = GSON.fromJson(obj.get("labelPresets"), LabelPreset[].class);
			List<LabelPreset> imported = presets != null ? Arrays.asList(presets) : List.of();
			LabelPresetStore.replaceMyPresets(imported);
		}
		return cfg;
	}

	public static WwConfig createDefaultConfig() {
		WwConfig cfg = new WwConfig();
		cfg.saveMigrationVersion = WwSaveMigration.CURRENT_SAVE_MIGRATION_VERSION;
		cfg.legacyColorLabelsForPresetMigration = false;
		migrateLabelDefaults(cfg);
		applyUiScaleDefaultsFromSystem(null, cfg);
		sanitize(cfg);
		return cfg;
	}

	public static void sanitize(WwConfig cfg) {
		migrateLabelDefaults(cfg);
		sanitizeNewFields(cfg);
		sanitizeColorRules(cfg);
	}

	private static void sanitizeNewFields(WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		if (cfg.labelIconFallbackId == null || cfg.labelIconFallbackId.isBlank()) {
			cfg.labelIconFallbackId = "minecraft:grass_block";
		} else if (cfg.labelIconFallbackId.length() > 128) {
			cfg.labelIconFallbackId = cfg.labelIconFallbackId.substring(0, 128);
		}
		cfg.labelTextDefaultName = sanitizeLabelTextDefaultName(cfg.labelTextDefaultName);
		if (cfg.targetIgnoresFoliage == null) {
			cfg.targetIgnoresFoliage = true;
		}
		if (cfg.deathWaypointAppearance == null) {
			cfg.deathWaypointAppearance = WwConfig.defaultDeathWaypointAppearance();
		}
		if (cfg.deathWaypointDeleteOnArrivalDefault == null) {
			cfg.deathWaypointDeleteOnArrivalDefault = true;
		}
		if (cfg.deathWaypointLimit <= 0) {
			cfg.deathWaypointLimit = 8;
		} else if (cfg.deathWaypointLimit > 32) {
			cfg.deathWaypointLimit = 32;
		}
		if (cfg.hopliteSupplyDropDeleteOnArrivalDefault == null) {
			cfg.hopliteSupplyDropDeleteOnArrivalDefault = true;
		}
		if (cfg.hopliteAutoPickDeleteOnArrivalDefault == null) {
			cfg.hopliteAutoPickDeleteOnArrivalDefault = true;
		}

		if (cfg.deathWaypointsAutoHiddenIds == null) {
			cfg.deathWaypointsAutoHiddenIds = new java.util.ArrayList<>();
		} else {
			final int cap = 256;
			java.util.LinkedHashSet<String> deduped = new java.util.LinkedHashSet<>();
			for (String raw : cfg.deathWaypointsAutoHiddenIds) {
				if (raw == null) continue;
				String id = raw.trim();
				if (id.isEmpty()) continue;
				deduped.add(id);
				if (deduped.size() >= cap) break;
			}
			cfg.deathWaypointsAutoHiddenIds.clear();
			cfg.deathWaypointsAutoHiddenIds.addAll(deduped);
		}

		sanitizeSpecialWaypointFadeDefaults(cfg);

		cfg.menuBackgroundDarknessPercent = Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent));
		if (cfg.uiAnimationMode == null) {
			cfg.uiAnimationMode = WwConfig.UiAnimationMode.ALL;
		}
		if (cfg.importExportLastFolder == null) {
			cfg.importExportLastFolder = "";
		}
		if (cfg.importExportLastFolder.length() > 512) {
			cfg.importExportLastFolder = cfg.importExportLastFolder.substring(0, 512);
		}

		if (cfg.waypointMenuSortOrder == null) {
			cfg.waypointMenuSortOrder = WwConfig.WaypointMenuSortOrder.PROXIMITY;
		}

		if (cfg.perWaypointEditor != null && cfg.perWaypointEditor.quickLabelFadeRange == null) {
			cfg.perWaypointEditor.quickLabelFadeRange = false;
		}

		// Hidden is no longer a user-facing display mode. Clamp legacy configs.
		if (cfg.singleWaypointDefaults != null && cfg.singleWaypointDefaults.displayMode == Waypoint.DisplayMode.HIDDEN) {
			cfg.singleWaypointDefaults.displayMode = Waypoint.DisplayMode.BOTH;
		}
		if (cfg.clumpDefaults != null && cfg.clumpDefaults.displayMode == Waypoint.DisplayMode.HIDDEN) {
			cfg.clumpDefaults.displayMode = Waypoint.DisplayMode.BOTH;
		}
		if (cfg.groupDefaults != null && cfg.groupDefaults.displayMode == Waypoint.DisplayMode.HIDDEN) {
			cfg.groupDefaults.displayMode = Waypoint.DisplayMode.LABEL_ONLY;
		}
		if (cfg.hopliteSupplyDropAppearance != null && cfg.hopliteSupplyDropAppearance.displayMode == Waypoint.DisplayMode.HIDDEN) {
			cfg.hopliteSupplyDropAppearance.displayMode = Waypoint.DisplayMode.LABEL_ONLY;
		}
		if (cfg.hopliteAutoPickAppearance != null && cfg.hopliteAutoPickAppearance.displayMode == Waypoint.DisplayMode.HIDDEN) {
			cfg.hopliteAutoPickAppearance.displayMode = Waypoint.DisplayMode.BOTH;
		}

		sanitizeTypeDefaultEyeOffsets(cfg);
	}

	private static String sanitizeLabelTextDefaultName(String raw) {
		if (raw == null) {
			return "";
		}
		String s = raw.trim();
		if (s.length() > 128) {
			s = s.substring(0, 128);
		}
		// Defensive: some Minecraft edit boxes render "<...>" placeholders; never persist them as real values.
		if (s.equalsIgnoreCase("<default name>") || s.equalsIgnoreCase("<default empty>")) {
			return "";
		}
		return s;
	}

	private static void sanitizeTypeDefaultEyeOffsets(WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		float min = LABEL_EYE_OFFSET_MIN;
		float max = LABEL_EYE_OFFSET_MAX;
		if (cfg.singleWaypointDefaults != null && cfg.singleWaypointDefaults.labelEyeOffset != null) {
			Float v = cfg.singleWaypointDefaults.labelEyeOffset;
			if (v == null || !Float.isFinite(v)) {
				cfg.singleWaypointDefaults.labelEyeOffset = null;
			} else {
				cfg.singleWaypointDefaults.labelEyeOffset = Math.max(min, Math.min(max, v));
			}
		}
		if (cfg.clumpDefaults != null && cfg.clumpDefaults.labelEyeOffset != null) {
			Float v = cfg.clumpDefaults.labelEyeOffset;
			if (v == null || !Float.isFinite(v)) {
				cfg.clumpDefaults.labelEyeOffset = null;
			} else {
				cfg.clumpDefaults.labelEyeOffset = Math.max(min, Math.min(max, v));
			}
		}
	}

	private static void sanitizeSpecialWaypointFadeDefaults(WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		if (cfg.deathWaypointAppearance == null) {
			cfg.deathWaypointAppearance = WwConfig.defaultDeathWaypointAppearance();
		}
		if (cfg.hopliteSupplyDropAppearance == null) {
			cfg.hopliteSupplyDropAppearance = WwConfig.defaultHopliteSupplyDropAppearance();
		}
		if (cfg.hopliteAutoPickAppearance == null) {
			cfg.hopliteAutoPickAppearance = WwConfig.defaultHopliteAutoPickAppearance();
		}

		// Special waypoint fade ranges: defaults must exist even for old configs that predate these fields.
		applyFadeDefaultsIfMissing(
			cfg.deathWaypointAppearance,
			(float) WaypointFadeDefaults.DEATH_LABEL_FADE_START_BLOCKS,
			(float) WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS
		);
		applyFadeDefaultsIfMissing(
			cfg.hopliteSupplyDropAppearance,
			(float) WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_START_BLOCKS,
			(float) WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS
		);
		applyFadeDefaultsIfMissing(
			cfg.hopliteAutoPickAppearance,
			(float) WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_START_BLOCKS,
			(float) WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_END_BLOCKS
		);
		applySpecialStylistDefaultsIfMissing(cfg.deathWaypointAppearance, WwConfig.defaultDeathWaypointAppearance());
		applySpecialStylistDefaultsIfMissing(cfg.hopliteSupplyDropAppearance, WwConfig.defaultHopliteSupplyDropAppearance());
		applySpecialStylistDefaultsIfMissing(cfg.hopliteAutoPickAppearance, WwConfig.defaultHopliteAutoPickAppearance());
	}

	private static void applySpecialStylistDefaultsIfMissing(WwConfig.HopliteAppearance target, WwConfig.HopliteAppearance defaults) {
		if (target == null || defaults == null) return;
		target.colorRule = WwConfig.DefaultColorRule.FIXED;
		target.labelType = Waypoint.LabelType.STYLIST;
		if (target.labelComposition == null && defaults.labelComposition != null) {
			target.labelComposition = LabelCompositions.deepCopy(defaults.labelComposition);
		}
		if (target.labelGlobals == null && defaults.labelGlobals != null) {
			target.labelGlobals = LabelGlobals.copy(defaults.labelGlobals);
		}
		if ((target.customIconFile == null || target.customIconFile.isBlank()) && defaults.customIconFile != null) {
			target.customIconFile = defaults.customIconFile;
		}
		if (defaults.waypointName != null && defaults.waypointName.contains("<status>")
			&& (target.waypointName == null || target.waypointName.isBlank() || "Death".equals(target.waypointName))) {
			target.waypointName = defaults.waypointName;
		}
		if (defaults.waypointName != null && defaults.waypointName.contains("<#>")
			&& (target.waypointName == null || target.waypointName.isBlank() || "Supply Drop".equals(target.waypointName))) {
			target.waypointName = defaults.waypointName;
		}
	}

	private static void applyFadeDefaultsIfMissing(WwConfig.HopliteAppearance a, float defStart, float defEnd) {
		if (a == null) {
			return;
		}
		if (a.labelFadeStartBlocks == null || !Float.isFinite(a.labelFadeStartBlocks) || a.labelFadeStartBlocks < 0.0f) {
			a.labelFadeStartBlocks = defStart;
		}
		if (a.labelFadeEndBlocks == null || !Float.isFinite(a.labelFadeEndBlocks) || a.labelFadeEndBlocks < 0.0f) {
			a.labelFadeEndBlocks = defEnd;
		}
		// Keep invariant: start >= end.
		if (a.labelFadeStartBlocks < a.labelFadeEndBlocks) {
			Float tmp = a.labelFadeStartBlocks;
			a.labelFadeStartBlocks = a.labelFadeEndBlocks;
			a.labelFadeEndBlocks = tmp;
		}
	}

	private static boolean sanitizeColorRules(WwConfig cfg) {
		if (cfg == null) {
			return false;
		}
		boolean changed = false;
		if (cfg.singleWaypointDefaults != null && cfg.singleWaypointDefaults.colorRule == WwConfig.DefaultColorRule.INHERIT) {
			cfg.singleWaypointDefaults.colorRule = WwConfig.DefaultColorRule.FIXED;
			changed = true;
		}
		if (cfg.clumpDefaults != null && cfg.clumpDefaults.colorRule == WwConfig.DefaultColorRule.INHERIT) {
			cfg.clumpDefaults.colorRule = WwConfig.DefaultColorRule.FIXED;
			changed = true;
		}
		if (cfg.groupDefaults != null && cfg.groupDefaults.colorRule == WwConfig.DefaultColorRule.INHERIT) {
			cfg.groupDefaults.colorRule = WwConfig.DefaultColorRule.FIXED;
			changed = true;
		}
		if (cfg.hopliteSupplyDropAppearance != null && cfg.hopliteSupplyDropAppearance.colorRule == WwConfig.DefaultColorRule.INHERIT) {
			cfg.hopliteSupplyDropAppearance.colorRule = WwConfig.DefaultColorRule.FIXED;
			changed = true;
		}
		if (cfg.hopliteAutoPickAppearance != null && cfg.hopliteAutoPickAppearance.colorRule == WwConfig.DefaultColorRule.INHERIT) {
			cfg.hopliteAutoPickAppearance.colorRule = WwConfig.DefaultColorRule.FIXED;
			changed = true;
		}
		return changed;
	}

	private static void applyUiScaleDefaultsFromSystem(JsonElement root, WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		JsonObject obj = (root != null && root.isJsonObject()) ? root.getAsJsonObject() : null;
		boolean missingIgnore = obj == null || !obj.has("ignoreMinecraftGuiScale");
		boolean missingScale = obj == null || !obj.has("waypointMenuGuiScale");

		if (missingIgnore) {
			cfg.ignoreMinecraftGuiScale = true;
		}
		if (missingScale) {
			cfg.waypointMenuGuiScale = recommendWaypointUiScale();
		}

		cfg.waypointMenuGuiScale = sanitizeWaypointMenuGuiScale(cfg.waypointMenuGuiScale);
	}

	private static void captureSaveMigrationInputs(JsonElement root, WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		JsonObject obj = root != null && root.isJsonObject() ? root.getAsJsonObject() : null;
		if (cfg.legacyColorLabelsForPresetMigration == null && obj != null && obj.has("colorLabels")) {
			try {
				cfg.legacyColorLabelsForPresetMigration = obj.get("colorLabels").getAsBoolean();
			} catch (Exception ignored) {
			}
		}
		if (cfg.legacyColorLabelsForPresetMigration == null && cfg.saveMigrationVersion <= 0) {
			cfg.legacyColorLabelsForPresetMigration = cfg.colorLabels;
		}
	}

	private static boolean markSaveMigrationApplied(WwConfig cfg) {
		if (cfg == null) {
			return false;
		}
		boolean changed = false;
		if (cfg.legacyColorLabelsForPresetMigration == null) {
			cfg.legacyColorLabelsForPresetMigration = cfg.colorLabels;
			changed = true;
		}
		if (cfg.saveMigrationVersion < WwSaveMigration.CURRENT_SAVE_MIGRATION_VERSION) {
			cfg.saveMigrationVersion = WwSaveMigration.CURRENT_SAVE_MIGRATION_VERSION;
			changed = true;
		}
		return changed;
	}

	private static float recommendWaypointUiScale() {
		try {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			if (mc != null && mc.getWindow() != null) {
				int h = mc.getWindow().getScreenHeight();
				// Requested defaults: 2 for 1080p, 3 for 1440p.
				return h >= 1400 ? 3.0f : 2.0f;
			}
		} catch (Throwable ignored) {
		}
		return 2.0f;
	}

	private static boolean applyLegacyFields(JsonElement root, WwConfig cfg) {
		if (cfg == null || root == null || !root.isJsonObject()) {
			return false;
		}
		JsonObject obj = root.getAsJsonObject();
		boolean shouldSave = false;

		// Migration: Random Colors boolean -> RandomColorsMode enum.
		if (!obj.has("randomColorsMode")) {
			if (obj.has("randomColors")) {
				try {
					boolean enabled = obj.get("randomColors").getAsBoolean();
					cfg.randomColorsMode = enabled ? WwConfig.RandomColorsMode.ON : WwConfig.RandomColorsMode.OFF;
				} catch (Exception ignored) {
				}
			} else if (cfg.randomColorsMode == null) {
				cfg.randomColorsMode = WwConfig.RandomColorsMode.ON;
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
		// menuBackgroundBlur removed in 0.3.0-dev; ignore if present.

		if (!obj.has("hopliteEnabled")) {
			cfg.hopliteEnabled = true;
			shouldSave = true;
		}
		if (!obj.has("fillOpacityPercent") || cfg.fillOpacityPercent == 25) {
			cfg.fillOpacityPercent = 10;
			shouldSave = true;
		}

		// Migration: Hoplite auto-pick icon switched from wooden pickaxe to a custom icon.
		if (cfg.hopliteAutoPickAppearance != null && "minecraft:wooden_pickaxe".equals(cfg.hopliteAutoPickAppearance.iconId)) {
			cfg.hopliteAutoPickAppearance.iconId = WaypointIcons.AUTOPICK_ICON_ID;
			shouldSave = true;
		}

		// Migration: pre-defaults configs -> Defaults page structs.
		if (!obj.has("singleWaypointDefaults")) {
			WwConfig.TypeDefaults d = new WwConfig.TypeDefaults();
			Waypoint.LabelType lt = cfg.defaultLabelType != null ? cfg.defaultLabelType : Waypoint.LabelType.INITIAL;
			d.displayMode = (lt == Waypoint.LabelType.NONE) ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
			d.labelType = (lt == Waypoint.LabelType.NONE) ? Waypoint.LabelType.INITIAL : lt;
			d.showDistance = cfg.showDistance;
			d.blockThroughWalls = cfg.renderThroughWalls;
			WwConfig.RandomColorsMode rcm = cfg.randomColorsMode != null ? cfg.randomColorsMode : WwConfig.RandomColorsMode.ON;
			d.colorRule = (rcm == WwConfig.RandomColorsMode.OFF) ? WwConfig.DefaultColorRule.FIXED : WwConfig.DefaultColorRule.RANDOM;
			d.fixedColorRgb = 0xFFFFFF;
			cfg.singleWaypointDefaults = d;
			shouldSave = true;
		}
		if (!obj.has("clumpDefaults")) {
			WwConfig.TypeDefaults d = new WwConfig.TypeDefaults();
			d.displayMode = Waypoint.DisplayMode.BOTH;
			d.labelType = Waypoint.LabelType.INITIAL;
			d.showDistance = cfg.showDistance;
			d.blockThroughWalls = cfg.renderThroughWalls;
			WwConfig.RandomColorsMode rcm = cfg.randomColorsMode != null ? cfg.randomColorsMode : WwConfig.RandomColorsMode.ON;
			d.colorRule = (rcm == WwConfig.RandomColorsMode.OFF) ? WwConfig.DefaultColorRule.FIXED : WwConfig.DefaultColorRule.RANDOM;
			d.fixedColorRgb = 0xAAAAAA;
			cfg.clumpDefaults = d;
			shouldSave = true;
		}
		if (!obj.has("groupDefaults")) {
			WwConfig.TypeDefaults d = new WwConfig.TypeDefaults();
			d.displayMode = Waypoint.DisplayMode.LABEL_ONLY;
			d.labelType = Waypoint.LabelType.TEXT;
			d.showDistance = cfg.showDistance;
			d.blockThroughWalls = cfg.renderThroughWalls;
			d.colorRule = WwConfig.DefaultColorRule.RANDOM;
			cfg.groupDefaults = d;
			shouldSave = true;
		}
		if (!obj.has("defaultsMode")) {
			cfg.defaultsMode = WwConfig.DefaultsMode.UNIFIED;
			shouldSave = true;
		} else if (cfg.defaultsMode == null) {
			cfg.defaultsMode = WwConfig.DefaultsMode.UNIFIED;
			shouldSave = true;
		}
		if (cfg.defaultsMode != WwConfig.DefaultsMode.UNIFIED) {
			cfg.defaultsMode = WwConfig.DefaultsMode.UNIFIED;
			shouldSave = true;
		}
		if (migrateHiddenLabelDefault(cfg.singleWaypointDefaults)) shouldSave = true;
		if (migrateHiddenLabelDefault(cfg.clumpDefaults)) shouldSave = true;
		if (migrateHiddenLabelDefault(cfg.groupDefaults)) shouldSave = true;
		if (cfg.singleWaypointDefaults != null) {
			if (defaultsDiffer(cfg.singleWaypointDefaults, cfg.clumpDefaults, cfg.groupDefaults)) {
				shouldSave = true;
			}
			copyDefaultsInto(cfg.singleWaypointDefaults, cfg.clumpDefaults);
			copyDefaultsInto(cfg.singleWaypointDefaults, cfg.groupDefaults);
		}
		if (!obj.has("perWaypointEditor")) {
			cfg.perWaypointEditor = new WwConfig.PerWaypointEditorCustomization();
			shouldSave = true;
		}

		// Sanitize: remove INHERIT color rule (no longer used).
		if (sanitizeColorRules(cfg)) {
			shouldSave = true;
		}
		sanitizeNewFields(cfg);

		// Zoom With FOV baseline: if Zoom With FOV is already ON but baseline is missing (older configs),
		// capture the user's normal FOV setting once and persist it.
		if (cfg.ignoreFov && !obj.has("ignoreFovBaselineDeg")) {
			try {
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
				if (mc != null && mc.options != null) {
					float v = (float) mc.options.fov().get();
					if (Float.isFinite(v)) {
						cfg.ignoreFovBaselineDeg = v;
						shouldSave = true;
					}
				}
			} catch (Throwable ignored) {
			}
		}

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
				int alpha = Math.max(0, Math.min(255, obj.get("debugLabelBgOpacity").getAsInt()));
				cfg.labelOpacityPercent = Math.max(0, Math.min(100, Math.round(alpha / 255.0f * 100.0f)));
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

		// Legacy: worldMarkersEnabled boolean (replaced by waypointRenderMode).
		if (cfg.waypointRenderMode == null && obj.has("worldMarkersEnabled")) {
			try {
				boolean enabled = obj.get("worldMarkersEnabled").getAsBoolean();
				cfg.waypointRenderMode = enabled ? WwConfig.WaypointRenderMode.ALL : WwConfig.WaypointRenderMode.NONE;
			} catch (Exception ignored) {
			}
		}

		return shouldSave;
	}

	private static void migrateLabelDefaults(WwConfig cfg) {
		if (cfg == null) {
			return;
		}

		if (cfg.pinnedBlockIcons == null) {
			cfg.pinnedBlockIcons = new java.util.ArrayList<>();
		}
		if (cfg.pinnedCustomIcons == null) {
			cfg.pinnedCustomIcons = new java.util.ArrayList<>();
		}
		sanitizePinnedIcons(cfg);

		if (cfg.toggleSneakIndicatorMode == null) {
			cfg.toggleSneakIndicatorMode = cfg.crawlToggleSneakIndicator
				? WwConfig.ToggleSneakIndicatorMode.WHEN_CRAWLING
				: WwConfig.ToggleSneakIndicatorMode.OFF;
		}
		cfg.crawlToggleSneakIndicator = cfg.toggleSneakIndicatorMode != WwConfig.ToggleSneakIndicatorMode.OFF;

		cfg.waypointMenuGuiScale = sanitizeWaypointMenuGuiScale(cfg.waypointMenuGuiScale);

		if (cfg.labelStyle == null) {
			cfg.labelStyle = WwConfig.LabelStyle.TEXT;
		}

		if (cfg.defaultLabelType == null) {
			cfg.defaultLabelType = cfg.labelStyle == WwConfig.LabelStyle.TEXT ? Waypoint.LabelType.TEXT : Waypoint.LabelType.INITIAL;
		}
		if (cfg.defaultIconLabelMode == null) {
			cfg.defaultIconLabelMode = Waypoint.IconLabelMode.BLOCK;
		}

		if (cfg.waypointRenderMode == null) {
			cfg.waypointRenderMode = WwConfig.WaypointRenderMode.ALL;
		}

		if (cfg.randomColorsMode == null) {
			cfg.randomColorsMode = WwConfig.RandomColorsMode.ON;
		}

		// These label behaviors are fixed now (kept out of settings UI).
		cfg.debugLabelBillboardMode = WwConfig.LabelBillboardMode.CAMERA;
		cfg.debugLabelUseConjugateRotation = false;
		cfg.debugLabelScaleWithDistance = true;
		cfg.debugLabelItemTransform = WwConfig.LabelItemTransform.GUI;
		cfg.debugLabelScaleMin = 0.0f;
		cfg.debugLabelScaleMax = 0.0f;
		cfg.debugLabelDistanceExponent = 1.0f;
		cfg.debugLabelEyeOffset = 2.5f;
		cfg.debugLabelYawOffset = 0.0f;
		cfg.debugLabelPitchOffset = 0.0f;

		if (cfg.waypointFadeOutRange < 0.5f || cfg.waypointFadeOutRange > 5.0f) {
			cfg.waypointFadeOutRange = 1.5f;
		}

		// If the user previously tuned DEBUG LABELS, carry those values into the new non-debug label settings.
		if (cfg.labelBgPad < 0.0f || (cfg.labelBgPad == 0.0f && cfg.debugLabelBgPad > 0.0f)) {
			cfg.labelBgPad = cfg.debugLabelBgPad > 0.0f ? cfg.debugLabelBgPad : 1.0f;
		}
		if (Math.abs(cfg.labelEyeOffset - 2.6f) < 0.01f) {
			cfg.labelEyeOffset = 2.5f;
		}
		if (!Float.isFinite(cfg.labelEyeOffset)) {
			cfg.labelEyeOffset = 2.5f;
		}
		cfg.labelEyeOffset = Math.max(LABEL_EYE_OFFSET_MIN, Math.min(LABEL_EYE_OFFSET_MAX, cfg.labelEyeOffset));
		if (cfg.labelOpacityPercent < 0 || cfg.labelOpacityPercent > 100) {
			if (cfg.debugLabelBgOpacity > 0) {
				cfg.labelOpacityPercent = Math.max(0, Math.min(100, Math.round(cfg.debugLabelBgOpacity / 255.0f * 100.0f)));
			} else {
				cfg.labelOpacityPercent = 50;
			}
		}
		if (cfg.groupCollapseDistance <= 0.0f) {
			cfg.groupCollapseDistance = 32.0f;
		}

		// 0.0.5+: dynamic label boxes, separate main/distance scaling.
		if (cfg.labelBgPad < 0.0f || cfg.labelBgPad > 24.0f) {
			cfg.labelBgPad = 1.0f;
		}
		if (cfg.labelContentScale <= 0.0f || cfg.labelContentScale > 5.0f) {
			cfg.labelContentScale = 1.0f;
		}
		if (cfg.distanceContentScale <= 0.0f || cfg.distanceContentScale > 5.0f || Math.abs(cfg.distanceContentScale - 0.82f) < 0.0001f) {
			cfg.distanceContentScale = 1.0f;
		}
		if (cfg.defaultLabelComposition != null
			&& cfg.defaultLabelComposition.distance != null
			&& Math.abs(cfg.defaultLabelComposition.distance.scale - 0.82f) < 0.0001f) {
			cfg.defaultLabelComposition.distance.scale = 1.0f;
		}
		if (cfg.defaultLabelComposition != null
			&& cfg.defaultLabelComposition.shape != null
			&& !cfg.defaultLabelComposition.shape.coloredFill
			&& cfg.defaultLabelComposition.shape.fillRgb == 0xFFFFFF) {
			cfg.defaultLabelComposition.shape.fillRgb = 0x000000;
		}
		if (cfg.defaultLabelComposition != null
			&& cfg.defaultLabelComposition.shape != null
			&& !cfg.defaultLabelComposition.shape.coloredOutline
			&& cfg.defaultLabelComposition.shape.outlineRgb == 0x000000) {
			cfg.defaultLabelComposition.shape.outlineRgb = 0xFFFFFF;
		}
		if (cfg.colorLabels) {
			cfg.ensureLabelComposition();
			if (cfg.defaultLabelComposition != null) {
				if (cfg.defaultLabelComposition.icon != null && cfg.defaultLabelComposition.icon.style != null) {
					cfg.defaultLabelComposition.icon.style.coloredFill = true;
				}
				if (cfg.defaultLabelComposition.text != null && cfg.defaultLabelComposition.text.style != null) {
					cfg.defaultLabelComposition.text.style.coloredFill = true;
				}
				if (cfg.defaultLabelComposition.distance != null && cfg.defaultLabelComposition.distance.style != null) {
					cfg.defaultLabelComposition.distance.style.coloredFill = true;
				}
			}
			cfg.colorLabels = false;
		}

		if (!Float.isFinite(cfg.labelFadeOutRange) || cfg.labelFadeOutRange < 0.0f || cfg.labelFadeOutRange > 1000.0f) {
			cfg.labelFadeOutRange = 1.0f;
		}
		if (cfg.labelFadeStartBlocks == null && cfg.labelFadeEndBlocks == null) {
			float legacy = cfg.labelFadeOutRange;
			legacy = Math.max(0.0f, legacy);
			cfg.labelFadeEndBlocks = legacy;
			cfg.labelFadeStartBlocks = legacy * 2.0f;
		}
		if (cfg.labelFadeStartBlocks == null) {
			cfg.labelFadeStartBlocks = 2.0f;
		}
		if (cfg.labelFadeEndBlocks == null) {
			cfg.labelFadeEndBlocks = 1.0f;
		}
		if (!Float.isFinite(cfg.labelFadeStartBlocks)) {
			cfg.labelFadeStartBlocks = 2.0f;
		}
		if (!Float.isFinite(cfg.labelFadeEndBlocks)) {
			cfg.labelFadeEndBlocks = 1.0f;
		}
		cfg.labelFadeStartBlocks = Math.max(0.0f, cfg.labelFadeStartBlocks);
		cfg.labelFadeEndBlocks = Math.max(0.0f, cfg.labelFadeEndBlocks);
		if (cfg.labelFadeStartBlocks < cfg.labelFadeEndBlocks) {
			float tmp = cfg.labelFadeStartBlocks;
			cfg.labelFadeStartBlocks = cfg.labelFadeEndBlocks;
			cfg.labelFadeEndBlocks = tmp;
		}
		if (!Double.isFinite(cfg.waypointScaleExponent)) {
			cfg.waypointScaleExponent = FIXED_WAYPOINT_SCALE_EXPONENT;
		}
		cfg.waypointScaleExponent = Math.max(0.0, Math.min(2.0, cfg.waypointScaleExponent));
		if (!Double.isFinite(cfg.labelScaleRefDistance) || cfg.labelScaleRefDistance < 1.0 || cfg.labelScaleRefDistance > 500.0) {
			cfg.labelScaleRefDistance = 50.0;
		}
		if (cfg.labelIconMaxPx < 8 || cfg.labelIconMaxPx > 96) {
			cfg.labelIconMaxPx = 26;
		}
		if (cfg.labelIconMinPx < 1 || cfg.labelIconMinPx > 16) {
			cfg.labelIconMinPx = 6;
		}
		if (!Double.isFinite(cfg.labelMinScaleFraction) || cfg.labelMinScaleFraction < 0.0 || cfg.labelMinScaleFraction > 1.0) {
			cfg.labelMinScaleFraction = 0.5;
		}
		if (cfg.universalAnchorSizes == null || cfg.universalAnchorSizes.length != 7) {
			cfg.universalAnchorSizes = new int[]{100, 50, 30, 20, 15, 10, 10};
		}
		for (int i = 0; i < cfg.universalAnchorSizes.length; i++) {
			cfg.universalAnchorSizes[i] = Mth.clamp(cfg.universalAnchorSizes[i], 1, 400);
		}
		// One-shot bump: if legacy pixel-target values are detected (max <= 60 — old defaults
		// were {50,19,11,7,7,6,6}), reset to the new percent defaults so users don't see tiny labels.
		if (!cfg.universalAnchorPercentMigrated) {
			boolean looksLegacy = true;
			int max = 0;
			for (int v : cfg.universalAnchorSizes) max = Math.max(max, v);
			if (max > 60) looksLegacy = false;
			if (looksLegacy) cfg.universalAnchorSizes = new int[]{100, 50, 30, 20, 15, 10, 10};
			cfg.universalAnchorPercentMigrated = true;
		}
		if (!Double.isFinite(cfg.labelSizeAdaptStrength)) {
			cfg.labelSizeAdaptStrength = 0.0;
		}
		cfg.labelSizeAdaptStrength = Math.max(0.0, Math.min(0.5, cfg.labelSizeAdaptStrength));
		if (cfg.scaleSlots == null || cfg.scaleSlots.length != 4) {
			cfg.scaleSlots = new WwConfig.ScaleSlot[]{ new WwConfig.ScaleSlot(), new WwConfig.ScaleSlot(), new WwConfig.ScaleSlot(), new WwConfig.ScaleSlot() };
		}
		for (int i = 0; i < cfg.scaleSlots.length; i++) {
			if (cfg.scaleSlots[i] == null) cfg.scaleSlots[i] = new WwConfig.ScaleSlot();
		}

		if (!Float.isFinite(cfg.ignoreFovBaselineDeg) || cfg.ignoreFovBaselineDeg < 10.0f || cfg.ignoreFovBaselineDeg > 170.0f) {
			cfg.ignoreFovBaselineDeg = 70.0f;
		}

		// Text shadow defaults (new in 0.0.3+). Use wrappers so we can detect "missing" vs user choice.
		if (cfg.labelTextShadow == null) {
			cfg.labelTextShadow = true;
		}
		if (cfg.labelTextShadowOpacityPercent < 0 || cfg.labelTextShadowOpacityPercent > 100) {
			cfg.labelTextShadowOpacityPercent = 70;
		}
		// This is now fixed (kept out of settings UI).
		cfg.labelTextShadowDarkenMul = 0.30f;
	}

	private static float sanitizeWaypointMenuGuiScale(float v) {
		if (!Float.isFinite(v)) {
			return 3.0f;
		}
		int rounded = Math.round(v);
		if (rounded < 1) rounded = 1;
		if (rounded > 5) rounded = 5;
		return (float) rounded;
	}

	private static void sanitizePinnedIcons(WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		if (cfg.pinnedBlockIcons == null) cfg.pinnedBlockIcons = new java.util.ArrayList<>();
		if (cfg.pinnedCustomIcons == null) cfg.pinnedCustomIcons = new java.util.ArrayList<>();
		final int cap = 96;
		LinkedHashSet<String> deduped = new LinkedHashSet<>();
		for (String raw : cfg.pinnedBlockIcons) {
			if (raw == null) continue;
			String id = raw.trim();
			if (id.isEmpty()) continue;
			deduped.add(id);
			if (deduped.size() >= cap) break;
		}
		cfg.pinnedBlockIcons.clear();
		cfg.pinnedBlockIcons.addAll(deduped);

		deduped.clear();
		for (String raw : cfg.pinnedCustomIcons) {
			if (raw == null) continue;
			String id = raw.trim();
			if (id.isEmpty()) continue;
			deduped.add(id);
			if (deduped.size() >= cap) break;
		}
		cfg.pinnedCustomIcons.clear();
		cfg.pinnedCustomIcons.addAll(deduped);
	}

	public static void save(WwConfig config) {
		WwSaveMigration.ensureOldDataBackupIfNeeded();
		Path path = getPath();
		try {
			Files.createDirectories(path.getParent());
		} catch (IOException ignored) {
		}
		Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
		Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
		try (BufferedWriter writer = Files.newBufferedWriter(tmp)) {
			GSON.toJson(config != null ? config : new WwConfig(), writer);
		} catch (IOException ignored) {
			return;
		}
		try {
			if (Files.exists(path)) {
				Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
			}
		} catch (IOException ignored) {
		}
		try {
			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException ignored) {
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored2) {
			}
		}
	}
}
