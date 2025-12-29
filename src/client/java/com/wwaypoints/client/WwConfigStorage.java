package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedHashSet;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class WwConfigStorage {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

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

	public static WwConfig load() {
		migrateLegacyConfigIfNeeded();
		Path path = getPath();
		if (!Files.exists(path)) {
			return new WwConfig();
		}
		try (BufferedReader reader = Files.newBufferedReader(path)) {
			JsonElement root = GSON.fromJson(reader, JsonElement.class);
			WwConfig loaded = root != null ? GSON.fromJson(root, WwConfig.class) : null;
			loaded = loaded != null ? loaded : new WwConfig();
			applyLegacyFields(root, loaded);
			migrateLabelDefaults(loaded);
			return loaded;
		} catch (Exception e) {
			// Fallback to backup if present.
			Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
			if (Files.exists(bak)) {
				try (BufferedReader reader = Files.newBufferedReader(bak)) {
					JsonElement root = GSON.fromJson(reader, JsonElement.class);
					WwConfig loaded = root != null ? GSON.fromJson(root, WwConfig.class) : null;
					loaded = loaded != null ? loaded : new WwConfig();
					applyLegacyFields(root, loaded);
					migrateLabelDefaults(loaded);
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
		WwConfig cfg = GSON.fromJson(root, WwConfig.class);
		if (cfg == null) {
			return null;
		}
		applyLegacyFields(root, cfg);
		migrateLabelDefaults(cfg);
		return cfg;
	}

	public static void sanitize(WwConfig cfg) {
		migrateLabelDefaults(cfg);
	}

	private static void applyLegacyFields(JsonElement root, WwConfig cfg) {
		if (cfg == null || root == null || !root.isJsonObject()) {
			return;
		}
		JsonObject obj = root.getAsJsonObject();

		// Default: showDistance should be ON for new installs, but preserve explicit user choice.
		if (!obj.has("showDistance")) {
			cfg.showDistance = true;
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
				cfg.iconScale = Math.max(0.5f, Math.min(4.0f, sizePx / 31.0f));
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
						cfg.labelBgPad = 2.0f;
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
	}

	private static void migrateLabelDefaults(WwConfig cfg) {
		if (cfg == null) {
			return;
		}

		if (cfg.pinnedBlockIcons == null) {
			cfg.pinnedBlockIcons = new java.util.ArrayList<>();
		}
		sanitizePinnedIcons(cfg);

		if (!(cfg.waypointMenuGuiScale >= 1.0f && cfg.waypointMenuGuiScale <= 5.0f)) {
			cfg.waypointMenuGuiScale = 3.0f;
		}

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

		// These label behaviors are fixed now (kept out of settings UI).
		cfg.debugLabelBillboardMode = WwConfig.LabelBillboardMode.CAMERA;
		cfg.debugLabelUseConjugateRotation = false;
		cfg.debugLabelScaleWithDistance = true;
		cfg.debugLabelItemTransform = WwConfig.LabelItemTransform.GUI;
		cfg.debugLabelScaleMin = 0.0f;
		cfg.debugLabelScaleMax = 0.0f;
		cfg.debugLabelDistanceExponent = 1.0f;
		cfg.debugLabelYawOffset = 0.0f;
		cfg.debugLabelPitchOffset = 0.0f;

		if (cfg.waypointFadeOutRange < 0.5f || cfg.waypointFadeOutRange > 5.0f) {
			cfg.waypointFadeOutRange = 1.5f;
		}

		// If the user previously tuned DEBUG LABELS, carry those values into the new non-debug label settings.
		if (cfg.labelBgPad < 0.0f || (cfg.labelBgPad == 0.0f && cfg.debugLabelBgPad > 0.0f)) {
			cfg.labelBgPad = cfg.debugLabelBgPad > 0.0f ? cfg.debugLabelBgPad : 2.0f;
		}
		if (cfg.labelEyeOffset <= 0.0f) {
			cfg.labelEyeOffset = cfg.debugLabelEyeOffset > 0.0f ? cfg.debugLabelEyeOffset : 2.6000001f;
		}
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
			cfg.labelBgPad = 2.0f;
		}
		if (cfg.labelContentScale <= 0.0f || cfg.labelContentScale > 3.0f) {
			cfg.labelContentScale = 1.15f;
		}
		if (cfg.distanceContentScale <= 0.0f || cfg.distanceContentScale > 3.0f) {
			cfg.distanceContentScale = 0.60f;
		}

		if (cfg.labelFadeOutRange < 0.1f || cfg.labelFadeOutRange > 5.0f) {
			cfg.labelFadeOutRange = 1.0f;
		}
		if (cfg.waypointScaleExponent < 0.05f || cfg.waypointScaleExponent > 2.0f) {
			cfg.waypointScaleExponent = 0.35f;
		}

		// Text shadow defaults (new in 0.0.3+). Use wrappers so we can detect "missing" vs user choice.
		if (cfg.labelTextShadow == null) {
			cfg.labelTextShadow = true;
		}
		if (cfg.labelTextShadowOpacityPercent < 0 || cfg.labelTextShadowOpacityPercent > 100) {
			cfg.labelTextShadowOpacityPercent = 70;
		}
		if (cfg.labelTextShadowDarkenMul < 0.05f || cfg.labelTextShadowDarkenMul > 1.0f) {
			cfg.labelTextShadowDarkenMul = 0.45f;
		}
	}

	private static void sanitizePinnedIcons(WwConfig cfg) {
		if (cfg == null || cfg.pinnedBlockIcons == null) {
			return;
		}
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
	}

	public static void save(WwConfig config) {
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
