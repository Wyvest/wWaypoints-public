package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.WaypointCreationStyle;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.SaveMigration;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.ModConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Mth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Persistence + in-memory cache for {@link LabelPreset} (My Presets). File on disk:
 * {@code wwaypoints/config/wwaypoints_label_presets.json}.
 *
 * <p>Layout:
 * <pre>{@code
 * {
 *   "formatVersion": 1,
 *   "myPresets": [ { ... LabelPreset ... }, ... ]
 * }
 * }</pre>
 *
 * <p>The Library catalog is code-defined ({@link BuiltInPresets}); using a Library entry copies a
 * fresh preset into My Presets. Built-ins can be Used arbitrarily many times.
 */
@Environment(EnvType.CLIENT)
public final class LabelPresetStore {
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
	private static final int FORMAT_VERSION = 1;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public static final String BLOCK_ONLY_PRESET_ID = "wwaypoints:block_only";

	private static volatile boolean loaded = false;
	private static final List<LabelPreset> MY_PRESETS = new ArrayList<>();
	private static final LabelPresetMigration MIGRATION = new LabelPresetMigration(MY_PRESETS);

	private LabelPresetStore() {
	}

	public static synchronized void resetForTests() {
		loaded = false;
		MY_PRESETS.clear();
	}

	public static synchronized void clearCacheForFactoryReset() {
		loaded = false;
		MY_PRESETS.clear();
	}

	private static Path getPath() {
		return ModPaths.configDir().resolve("wwaypoints_label_presets.json");
	}

	private static Path getLegacyPath() {
		return ModPaths.legacyConfigDir().resolve("wwaypoints_label_presets.json");
	}

	/** Loads from disk if not already loaded. Bootstraps default built-ins on first run. */
	public static synchronized void ensureLoaded() {
		if (loaded) return;
		SaveMigration.ensureOldDataBackupIfNeeded();
		loaded = true;
		MY_PRESETS.clear();

		Path path = getPath();
		Path readPath = path;
		boolean loadedFromLegacyPath = false;
		boolean presetFileExists = Files.exists(readPath);
		if (!Files.exists(readPath)) {
			Path legacyPath = getLegacyPath();
			if (Files.exists(legacyPath)) {
				readPath = legacyPath;
				loadedFromLegacyPath = true;
				presetFileExists = true;
			}
		}
		if (Files.exists(readPath)) {
			try (BufferedReader reader = Files.newBufferedReader(readPath)) {
				JsonElement root = GSON.fromJson(reader, JsonElement.class);
				if (root != null && root.isJsonObject()) {
					LabelPresetJsonCodec.read(root.getAsJsonObject(), GSON, MY_PRESETS, FORMAT_VERSION, LOGGER);
				}
			} catch (Exception e) {
				LOGGER.warn("Failed to read label presets file {}", readPath, e);
				Path bak = readPath.resolveSibling(readPath.getFileName().toString() + ".bak");
				if (Files.exists(bak)) {
					try (BufferedReader reader = Files.newBufferedReader(bak)) {
						JsonElement root = GSON.fromJson(reader, JsonElement.class);
						if (root != null && root.isJsonObject()) {
							LabelPresetJsonCodec.read(root.getAsJsonObject(), GSON, MY_PRESETS, FORMAT_VERSION, LOGGER);
						}
					} catch (Exception ignored) {
					}
				}
			}
		}
		boolean installShippingDefaults = !presetFileExists || loadedFromLegacyPath;
		boolean migrated = MIGRATION.normalizeLegacyDefaultPresetCopies();
		bootstrapDefaultsIfEmpty(installShippingDefaults);
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && p.composition != null) {
				LabelCompositions.migrate(p.composition);
			}
			if (p != null && (p.builtInId == null || p.builtInId.isBlank())) {
				BuiltInPresets.Definition def = MIGRATION.builtInDefinitionForUntouchedNameCopy(p);
				if (def != null) {
					p.builtInId = def.builtInId();
					migrated = true;
				}
			}
			if (p != null && p.globals == null) {
				p.globals = p.builtInId != null ? BuiltInPresets.globalsFor(p.builtInId) : new LabelGlobals();
				migrated = true;
			}
			if (p != null && MIGRATION.upgradeOldModernDefault(p)) {
				migrated = true;
			}
			if (MIGRATION.ensureOrigin(p)) {
				migrated = true;
			}
		}
		if (installShippingDefaults && ensureDefaultInstalledPresets()) {
			migrated = true;
		}
		if (ensureBlockOnlyPreset()) {
			migrated = true;
		}
		if (pinBlockOnlyPresetToBottom()) {
			migrated = true;
		}
		if (ensureAtLeastOneVisible()) {
			migrated = true;
		}
		if (migrated || loadedFromLegacyPath) save();
	}


	private static void bootstrapDefaultsIfEmpty(boolean installShippingDefaults) {
		if (MY_PRESETS.isEmpty() && installShippingDefaults) {
			for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
				useBuiltInNoSave(bid);
			}
			save();
		}
		boolean changed = MIGRATION.removeRetiredDevPresetCopies();
		if (MY_PRESETS.isEmpty() && installShippingDefaults) {
			for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
				useBuiltInNoSave(bid);
			}
			changed = true;
		}
		if (installShippingDefaults) {
			changed |= MIGRATION.orderDefaultInstalledFirst();
		}
		if (changed) {
			save();
		}
	}

	private static boolean ensureDefaultInstalledPresets() {
		boolean changed = false;
		for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
			BuiltInPresets.Definition def = BuiltInPresets.find(bid);
			if (def == null || findByBuiltInIdNoLoad(bid) != null) {
				continue;
			}
			LabelPreset sameName = findByDisplayNameNoLoad(def.displayName());
			if (MIGRATION.isUntouchedBuiltInCopy(sameName, def)) {
				sameName.builtInId = def.builtInId();
				sameName.composition = def.factory().get();
				sameName.globals = def.globalsFactory().get();
				sameName.lastModifiedMs = System.currentTimeMillis();
				changed = true;
				continue;
			}
			useBuiltInNoSave(bid);
			changed = true;
		}
		return changed;
	}

	private static boolean ensureBlockOnlyPreset() {
		LabelPreset preset = findByIdNoLoad(BLOCK_ONLY_PRESET_ID);
		boolean changed = false;
		if (preset == null) {
			preset = new LabelPreset(
				BLOCK_ONLY_PRESET_ID,
				"Block Only",
				"builtin.block_only",
				BuiltInPresets.compositionFor("builtin.icon"),
				BuiltInPresets.globalsFor("builtin.icon")
			);
			preset.createdAtMs = 0L;
			MY_PRESETS.add(preset);
			changed = true;
		}
		if (!"Block Only".equals(preset.name)) {
			preset.name = "Block Only";
			changed = true;
		}
		if (!preset.blockOnly) {
			preset.blockOnly = true;
			changed = true;
		}
		if (preset.visibleInLists) {
			preset.visibleInLists = false;
			changed = true;
		}
		if (!preset.blockRender) {
			preset.blockRender = true;
			changed = true;
		}
		if (preset.colorRule == null) {
			preset.colorRule = ModConfig.DefaultColorRule.RANDOM;
			changed = true;
		}
		return changed;
	}

	private static boolean pinBlockOnlyPresetToBottom() {
		LabelPreset preset = findByIdNoLoad(BLOCK_ONLY_PRESET_ID);
		if (preset == null) {
			return false;
		}
		int current = MY_PRESETS.indexOf(preset);
		if (current == MY_PRESETS.size() - 1) {
			return false;
		}
		MY_PRESETS.remove(current);
		MY_PRESETS.add(preset);
		return true;
	}

	private static LabelPreset findByIdNoLoad(String id) {
		if (id == null) return null;
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && id.equals(p.id)) return p;
		}
		return null;
	}

	public static synchronized void resetToShippingDefaults() {
		ensureLoaded();
		MY_PRESETS.clear();
		for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
			useBuiltInNoSave(bid);
		}
		ensureBlockOnlyPreset();
		pinBlockOnlyPresetToBottom();
		ensureAtLeastOneVisible();
		save();
	}

	/**
	 * Targeted, NON-destructive migration: walks My Presets and, for any entry matching a
	 * current built-in, overwrites ONLY its scale-curve fields with the current shipping values.
	 * Composition and per-element scales are left alone.
	 */
	public static synchronized void retuneScaleCurvesFromBuiltIns() {
		ensureLoaded();
		if (MIGRATION.normalizeBuiltInPresetCopies()) {
			save();
			return;
		}
		boolean changed = false;
		for (LabelPreset p : MY_PRESETS) {
			if (p == null || p.globals == null) continue;
			// Match by builtInId first, then fall back to NAME for legacy copies.
			BuiltInPresets.Definition def = null;
			if (p.builtInId != null) {
				def = BuiltInPresets.find(p.builtInId);
			}
			if (def == null) {
				def = MIGRATION.builtInDefinitionForUntouchedNameCopy(p);
			}
			if (def == null) continue;
			if (!MIGRATION.isUntouchedBuiltInCopy(p, def)) continue;
			LabelGlobals shipping = def.globalsFactory().get();
			if (shipping == null) continue;
			p.globals.scaleExp = shipping.scaleExp;
			p.globals.scaleRefDistance = shipping.scaleRefDistance;
			p.globals.scaleMaxPx = shipping.scaleMaxPx;
			p.globals.scaleMinPx = shipping.scaleMinPx;
			p.globals.scaleSizeAdaptStrength = shipping.scaleSizeAdaptStrength;
			p.globals.scaleNearClamp = shipping.scaleNearClamp;
			// Anchor arrays — the universal scaling protocol. Only overwrite if the user hasn't
			// already populated them (so re-launches don't stomp on tuning).
			if (p.globals.scaleAnchorDistances == null || p.globals.scaleAnchorSizes == null
				|| p.globals.scaleAnchorDistances.length != p.globals.scaleAnchorSizes.length) {
				p.globals.scaleAnchorDistances = shipping.scaleAnchorDistances != null ? shipping.scaleAnchorDistances.clone() : null;
				p.globals.scaleAnchorSizes = shipping.scaleAnchorSizes != null ? shipping.scaleAnchorSizes.clone() : null;
			}
			p.globals.totalScale = shipping.totalScale;
			changed = true;
		}
		if (changed) save();
	}

	/** Always creates a brand-new My Preset copied from the built-in. */
	public static synchronized LabelPreset useBuiltIn(String builtInId) {
		ensureLoaded();
		LabelPreset p = useBuiltInNoSave(builtInId);
		if (p != null) save();
		return p;
	}

	public static synchronized String suggestedNameForBuiltIn(String builtInId) {
		ensureLoaded();
		BuiltInPresets.Definition def = BuiltInPresets.find(builtInId);
		return uniquePresetName(def != null ? def.displayName() : "Preset");
	}

	public static synchronized String suggestedCopyName(LabelPreset source) {
		ensureLoaded();
		String base = source != null ? displayName(source) : "Preset";
		if (base == null || base.isBlank() || "No presets".equals(base)) {
			base = "Preset";
		}
		return uniquePresetName(base + " Copy");
	}

	public static String normalizePresetName(String name) {
		return name != null ? name.trim() : "";
	}

	public static boolean isValidPresetName(String name) {
		return !normalizePresetName(name).isEmpty();
	}

	/** Creates a brand-new My Preset copied from a built-in using the user-confirmed name. */
	public static synchronized LabelPreset createFromBuiltIn(String builtInId, String name) {
		ensureLoaded();
		BuiltInPresets.Definition definition = BuiltInPresets.find(builtInId);
		if (definition == null) return null;
		String normalized = normalizePresetName(name);
		if (normalized.isEmpty()) normalized = uniquePresetName(definition.displayName());
		LabelPreset preset = LabelPresetFactory.fromBuiltIn(definition, normalized, MIGRATION);
		MY_PRESETS.add(preset);
		save();
		return preset;
	}

	public static synchronized LabelPreset duplicatePreset(String sourcePresetId, String name) {
		ensureLoaded();
		LabelPreset source = findById(sourcePresetId);
		if (source == null || isBlockOnlyPreset(source)) return null;
		String normalized = normalizePresetName(name);
		if (normalized.isEmpty()) normalized = suggestedCopyName(source);
		LabelPreset copy = LabelPresetFactory.duplicate(source, normalized, MIGRATION);
		MY_PRESETS.add(copy);
		save();
		return copy;
	}

	public static synchronized LabelPreset importPreset(
		String name, String sourceBuiltInId, LabelComposition composition, LabelGlobals globals,
		boolean blockRender, boolean visibleInLists, boolean blockThroughWalls,
		int outlineOpacityPercent, int fillOpacityPercent, Float outlineThickness,
		ModConfig.DefaultColorRule colorRule, int fixedColorRgb, String originBuiltInId,
		String originPresetId, LabelComposition originComposition, LabelGlobals originGlobals
	) {
		ensureLoaded();
		String normalized = normalizePresetName(name);
		if (normalized.isEmpty()) normalized = "Imported Preset";
		normalized = uniquePresetName(normalized);
		LabelPreset preset = LabelPresetFactory.imported(
			normalized, sourceBuiltInId, composition, globals, blockRender, visibleInLists,
			blockThroughWalls, outlineOpacityPercent, fillOpacityPercent, outlineThickness,
			colorRule, fixedColorRgb, originBuiltInId, originPresetId, originComposition,
			originGlobals, MIGRATION
		);
		MY_PRESETS.add(preset);
		save();
		return preset;
	}

    /** Assign the receipt identity before the single atomic write, so crash recovery cannot duplicate it. */
    public static synchronized LabelPreset importSharedPreset(String receiptId, LabelPreset source) {
        ensureLoaded();
        LabelPreset existing = findById(receiptId);
        if (existing != null) return existing;
        LabelPreset preset = LabelPresetFactory.imported(uniquePresetName(normalizePresetName(source.name)),
            source.builtInId, source.composition, source.globals, source.blockRender, source.visibleInLists,
            source.blockThroughWalls, source.outlineOpacityPercent, source.fillOpacityPercent, source.outlineThickness,
            source.colorRule, source.fixedColorRgb, source.originBuiltInId, null,
            source.originComposition, source.originGlobals, MIGRATION);
        preset.id = receiptId;
        preset.originColorRule = source.originColorRule;
        preset.originFixedColorRgb = source.originFixedColorRgb;
        MY_PRESETS.add(preset);
        save();
        return preset;
    }

	private static LabelPreset useBuiltInNoSave(String builtInId) {
		BuiltInPresets.Definition definition = BuiltInPresets.find(builtInId);
		if (definition == null) return null;
		LabelPreset preset = LabelPresetFactory.fromBuiltIn(
			definition, uniquePresetName(definition.displayName()), MIGRATION);
		MY_PRESETS.add(preset);
		return preset;
	}

	private static String uniquePresetName(String base) {
		if (base == null || base.isBlank()) base = "Preset";
		String candidate = base;
		int n = 2;
		while (nameExists(candidate)) {
			candidate = base + " (" + n + ")";
			n++;
		}
		return candidate;
	}

	private static boolean nameExists(String name) {
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && name.equals(p.name)) return true;
		}
		return false;
	}

	private static LabelPreset findByDisplayNameNoLoad(String name) {
		if (name == null || name.isBlank()) return null;
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && p.name != null && name.trim().equalsIgnoreCase(p.name.trim())) return p;
		}
		return null;
	}

	private static LabelPreset findByBuiltInIdNoLoad(String builtInId) {
		if (builtInId == null || builtInId.isBlank()) return null;
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && builtInId.equals(p.builtInId)) return p;
		}
		return null;
	}

	private static String builtInIdForDisplayName(String name) {
		if (name == null || name.isBlank()) return null;
		String trimmed = name.trim();
		for (BuiltInPresets.Definition def : BuiltInPresets.all()) {
			if (def.displayName() != null && (def.displayName().equalsIgnoreCase(trimmed) || trimmed.matches("(?i)" + java.util.regex.Pattern.quote(def.displayName()) + " \\([0-9]+\\)"))) {
				return def.builtInId();
			}
		}
		return null;
	}

	public static synchronized List<LabelPreset> myPresets() {
		ensureLoaded();
		pinBlockOnlyPresetToBottom();
		return new ArrayList<>(MY_PRESETS);
	}

	public static synchronized void replaceMyPresets(List<LabelPreset> presets) {
		ensureLoaded();
		MY_PRESETS.clear();
		if (presets != null) {
			for (LabelPreset p : presets) {
				if (p == null) continue;
				if (p.id == null || p.id.isBlank()) {
					p.id = UUID.randomUUID().toString();
				}
				if (p.name == null || p.name.isBlank()) {
					p.name = "Preset";
				}
				if (p.composition != null) {
					LabelCompositions.migrate(p.composition);
				}
				if (p.globals == null) {
					p.globals = new LabelGlobals();
				}
				MIGRATION.ensureOrigin(p);
				MY_PRESETS.add(p);
			}
		}
		bootstrapDefaultsIfEmpty(false);
		ensureBlockOnlyPreset();
		pinBlockOnlyPresetToBottom();
		ensureAtLeastOneVisible();
		save();
	}

	public static synchronized List<LabelPreset> visiblePresets() {
		ensureLoaded();
		ArrayList<LabelPreset> out = new ArrayList<>();
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && p.visibleInLists && !isBlockOnlyPreset(p)) {
				out.add(p);
			}
		}
		return out;
	}

	public static synchronized boolean setVisibleInLists(String presetId, boolean visible) {
		ensureLoaded();
		LabelPreset p = findById(presetId);
		if (p == null) return false;
		if (isBlockOnlyPreset(p)) return false;
		if (!visible && visiblePresetCountExcept(presetId) <= 0) {
			return false;
		}
		p.visibleInLists = visible;
		p.lastModifiedMs = System.currentTimeMillis();
		save();
		return true;
	}

	public static synchronized LabelPreset defaultPreset() {
		ensureLoaded();
		LabelPreset icon = findByBuiltInIdNoLoad("builtin.icon");
		if (icon != null) {
			return icon;
		}
		for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
			BuiltInPresets.Definition def = BuiltInPresets.find(bid);
			LabelPreset preset = findByBuiltInIdNoLoad(bid);
			if (preset == null) {
				preset = def != null ? findByDisplayNameNoLoad(def.displayName()) : null;
			}
			if (preset != null) return preset;
		}
		return MY_PRESETS.isEmpty() ? null : MY_PRESETS.get(0);
	}

	public static synchronized String defaultPresetId() {
		LabelPreset preset = defaultPreset();
		return preset != null ? preset.id : "";
	}

	public static synchronized String validPresetIdOrDefault(String presetId) {
		ensureLoaded();
		if (presetId != null && !presetId.isBlank()) {
			LabelPreset preset = findById(presetId);
			if (preset != null) {
				return preset.id;
			}
		}
		return defaultPresetId();
	}

	public static synchronized boolean repairCreationPresetId(WaypointCreationStyle defaults, String fallbackPresetId, boolean replaceSimpleBuiltIn) {
		if (defaults == null) {
			return false;
		}
		ensureLoaded();
		LabelPreset current = defaults.presetId != null && !defaults.presetId.isBlank()
			? findById(defaults.presetId)
			: null;
		boolean needsRepair = current == null || (replaceSimpleBuiltIn && "builtin.simple".equals(current.builtInId));
		if (!needsRepair) {
			return false;
		}
		String fallback = fallbackPresetId != null && !fallbackPresetId.isBlank() && findById(fallbackPresetId) != null
			? fallbackPresetId
			: defaultPresetId();
		if (fallback == null || fallback.isBlank() || fallback.equals(defaults.presetId)) {
			return false;
		}
		defaults.presetId = fallback;
		return true;
	}

	public static synchronized String builtInPresetId(String builtInId) {
		ensureLoaded();
		LabelPreset preset = findByBuiltInIdNoLoad(builtInId);
		if (preset == null) {
			BuiltInPresets.Definition def = BuiltInPresets.find(builtInId);
			if (def == null) {
				return "";
			}
			preset = useBuiltInNoSave(builtInId);
			if (preset != null) {
				save();
			}
		}
		return preset != null ? preset.id : "";
	}

	public static synchronized String builtInPresetIdIfInstalled(String builtInId) {
		ensureLoaded();
		LabelPreset preset = findByBuiltInIdNoLoad(builtInId);
		return preset != null ? preset.id : "";
	}

	public static synchronized LabelPreset findById(String id) {
		ensureLoaded();
		if (id == null) return null;
		for (LabelPreset p : MY_PRESETS) {
			if (id.equals(p.id)) return p;
		}
		return null;
	}

	/** Returns the composition associated with a preset id, or {@code null} if not found. */
	public static LabelComposition getCompositionForPresetId(String presetId) {
		LabelPreset p = findById(presetId);
		return p != null ? p.composition : null;
	}

	public static LabelGlobals getGlobalsForPresetId(String presetId) {
		LabelPreset p = findById(presetId);
		return p != null ? p.globals : null;
	}

	public static LabelComposition builtInCompositionForPreset(LabelPreset preset) {
		if (preset == null || preset.builtInId == null || preset.builtInId.isBlank()) return null;
		return BuiltInPresets.compositionFor(preset.builtInId);
	}

	public static LabelGlobals builtInGlobalsForPreset(LabelPreset preset) {
		if (preset == null || preset.builtInId == null || preset.builtInId.isBlank()) return null;
		return BuiltInPresets.globalsFor(preset.builtInId);
	}

	public static LabelComposition originCompositionForPreset(LabelPreset preset) {
		ensureLoaded();
		if (preset == null) return null;
		if (preset.originComposition != null) {
			return LabelCompositions.deepCopy(preset.originComposition);
		}
		LabelComposition builtIn = builtInCompositionForPreset(preset);
		return builtIn != null ? builtIn : (preset.composition != null ? LabelCompositions.deepCopy(preset.composition) : null);
	}

	public static LabelGlobals originGlobalsForPreset(LabelPreset preset) {
		ensureLoaded();
		if (preset == null) return null;
		if (preset.originGlobals != null) {
			return LabelGlobals.copy(preset.originGlobals);
		}
		LabelGlobals builtIn = builtInGlobalsForPreset(preset);
		return LabelGlobals.copy(builtIn != null ? builtIn : (preset.globals != null ? preset.globals : new LabelGlobals()));
	}

	public static boolean blockRenderForPresetId(String presetId) {
		LabelPreset p = findById(presetId);
		return p == null || p.blockRender;
	}

	public static boolean isModifiedBuiltIn(LabelPreset preset) {
		ensureLoaded();
		if (preset == null || !preset.isBuiltIn()) return false;
		LabelComposition builtInComposition = BuiltInPresets.compositionFor(preset.builtInId);
		LabelGlobals builtInGlobals = BuiltInPresets.globalsFor(preset.builtInId);
		return !LabelCompositions.equals(preset.composition, builtInComposition) || !LabelGlobals.equals(preset.globals, builtInGlobals);
	}

	public static String displayNameWithState(LabelPreset preset) {
		if (preset == null) return "No presets";
		String name = preset.name == null || preset.name.isBlank() ? "(unnamed)" : preset.name;
		return name;
	}

	public static String displayName(LabelPreset preset) {
		return displayNameWithState(preset);
	}

	public static boolean waypointHasDisplayCustomStyle(Waypoint waypoint, LabelPreset preset) {
		return waypointHasCustomStyle(waypoint, preset, true);
	}

	public static boolean waypointHasExactCustomStyle(Waypoint waypoint, LabelPreset preset) {
		return waypointHasCustomStyle(waypoint, preset, false);
	}

	private static boolean waypointHasCustomStyle(Waypoint waypoint, LabelPreset preset, boolean ignoreSourcedCompositionFields) {
		if (waypoint == null) return false;
		boolean hasComposition = waypoint.hasLabelComposition();
		boolean hasGlobals = waypoint.hasLabelGlobals();
		if (!hasComposition && !hasGlobals) return false;
		if (preset == null) return true;
		boolean compositionMatches = !hasComposition || (
			ignoreSourcedCompositionFields
				? LabelCompositions.equalsIgnoringSourcedFields(waypoint.getLabelComposition(), preset.composition)
				: LabelCompositions.equals(waypoint.getLabelComposition(), preset.composition)
		);
		boolean globalsMatches = !hasGlobals || LabelGlobals.equals(waypoint.getLabelGlobals(), preset.globals);
		return !compositionMatches || !globalsMatches;
	}

	/** Save a brand-new user preset (no builtInId). Returns the created preset. */
	public static synchronized LabelPreset saveAsNew(String name, LabelComposition composition) {
		return saveAsNew(name, composition, null);
	}

	public static synchronized LabelPreset saveAsNew(String name, LabelComposition composition, LabelGlobals globals) {
		ensureLoaded();
		LabelPreset p = new LabelPreset(UUID.randomUUID().toString(),
			(name == null || name.isBlank()) ? "New Preset" : name.trim(),
			null,
			LabelCompositions.deepCopy(composition),
			LabelGlobals.copy(globals != null ? globals : new LabelGlobals()));
		MIGRATION.setSelfOrigin(p);
		MY_PRESETS.add(p);
		save();
		return p;
	}

	public static synchronized LabelPreset createDefaultTextPreset(String name) {
		return createFromBuiltIn("builtin.text", name);
	}

	/** Overwrite an existing preset's composition (used by "Update Preset" in the editor). */
	public static synchronized boolean updatePreset(String presetId, LabelComposition newComposition) {
		return updatePreset(presetId, newComposition, null);
	}

	public static synchronized boolean updatePreset(String presetId, LabelComposition newComposition, LabelGlobals newGlobals) {
		ensureLoaded();
		LabelPreset p = findById(presetId);
		if (p == null) return false;
		p.composition = LabelCompositions.deepCopy(newComposition);
		if (newGlobals != null) {
			p.globals = LabelGlobals.copy(newGlobals);
		} else if (p.globals == null) {
			p.globals = new LabelGlobals();
		}
		p.lastModifiedMs = System.currentTimeMillis();
		save();
		return true;
	}

	public static synchronized boolean updatePresetColorPolicy(
		String presetId,
		ModConfig.DefaultColorRule colorRule,
		int fixedColorRgb
	) {
		ensureLoaded();
		LabelPreset p = findById(presetId);
		if (p == null) return false;
		ModConfig.DefaultColorRule normalized = colorRule == ModConfig.DefaultColorRule.FIXED
			? ModConfig.DefaultColorRule.FIXED
			: ModConfig.DefaultColorRule.RANDOM;
		int rgb = fixedColorRgb & 0xFFFFFF;
		if (p.colorRule == normalized && p.fixedColorRgb == rgb) {
			return false;
		}
		com.wwaypoints.client.LabelPresetColorService.ensureColorOrigin(p);
		p.colorRule = normalized;
		p.fixedColorRgb = rgb;
		p.lastModifiedMs = System.currentTimeMillis();
		save();
		return true;
	}

	public static synchronized boolean renamePreset(String presetId, String newName) {
		ensureLoaded();
		LabelPreset p = findById(presetId);
		if (p == null) return false;
		p.name = (newName == null || newName.isBlank()) ? p.name : newName.trim();
		p.lastModifiedMs = System.currentTimeMillis();
		save();
		return true;
	}

	/** Revert a built-in preset's composition to the factory default. Keeps id and name. */
	public static synchronized boolean revertBuiltIn(String presetId) {
		ensureLoaded();
		LabelPreset p = findById(presetId);
		if (p == null || p.builtInId == null) return false;
		LabelComposition fresh = BuiltInPresets.compositionFor(p.builtInId);
		if (fresh == null) return false;
		p.composition = fresh;
		p.globals = BuiltInPresets.globalsFor(p.builtInId);
		p.lastModifiedMs = System.currentTimeMillis();
		save();
		return true;
	}

	public static synchronized boolean movePreset(String presetId, int targetIndex) {
		ensureLoaded();
		if (presetId == null) return false;
		if (BLOCK_ONLY_PRESET_ID.equals(presetId)) return false;
		int from = -1;
		for (int i = 0; i < MY_PRESETS.size(); i++) {
			LabelPreset p = MY_PRESETS.get(i);
			if (p != null && presetId.equals(p.id)) {
				from = i;
				break;
			}
		}
		if (from < 0) return false;
		int maxTarget = Math.max(0, MY_PRESETS.size() - (findByIdNoLoad(BLOCK_ONLY_PRESET_ID) != null ? 2 : 1));
		targetIndex = Mth.clamp(targetIndex, 0, maxTarget);
		if (from == targetIndex) return false;
		LabelPreset p = MY_PRESETS.remove(from);
		MY_PRESETS.add(targetIndex, p);
		pinBlockOnlyPresetToBottom();
		p.lastModifiedMs = System.currentTimeMillis();
		save();
		return true;
	}

	/** Snapshot of a label's distance-scale curve parameters. Per-waypoint, sourced from the
	 *  waypoint's bound preset's {@link LabelGlobals} if available, else from the global cfg. */
	public record CurveParams(double exp, double refDistance, int minPx, int maxPx, double sizeAdaptStrength, boolean nearClamp,
	                          int[] anchorDistances, int[] anchorSizes) {}

	/** Log-distance lerp into the anchor table. Returns target px at the given distance. */
	public static float interpolateAnchorPx(int[] distances, int[] sizes, double distance) {
		return LabelPresetResolver.interpolateAnchorPx(distances, sizes, distance);
	}

	public static CurveParams effectiveCurveFor(Waypoint waypoint, ModConfig config) {
		return LabelPresetResolver.effectiveCurveFor(waypoint, config);
	}

	public static LabelComposition effectiveComposition(Waypoint waypoint, ModConfig config) {
		return LabelPresetResolver.effectiveComposition(waypoint, config);
	}

	public static LabelGlobals effectiveGlobals(Waypoint waypoint) {
		return LabelPresetResolver.effectiveGlobals(waypoint);
	}


	/**
	 * Removes a preset from My Presets. Caller is responsible for handling waypoints that reference it.
	 * Returns {@code true} if a preset was removed.
	 */
	public static synchronized boolean deletePreset(String presetId) {
		ensureLoaded();
		LabelPreset target = findById(presetId);
		if (target == null) return false;
		if (isBlockOnlyPreset(target)) return false;
		if (normalPresetCountExcept(presetId) <= 0) return false;
		MY_PRESETS.removeIf(p -> presetId.equals(p.id));
		ensureAtLeastOneVisible();
		save();
		return true;
	}

	public static boolean isBlockOnlyPreset(LabelPreset preset) {
		return preset != null && (preset.blockOnly || BLOCK_ONLY_PRESET_ID.equals(preset.id));
	}

	public static synchronized boolean resetPresetToOrigin(String presetId) {
		ensureLoaded();
		LabelPreset p = findById(presetId);
		if (p == null) return false;
		LabelComposition originComp = originCompositionForPreset(p);
		LabelGlobals originGlobals = originGlobalsForPreset(p);
		if (originComp == null && originGlobals == null) return false;
		if (originComp != null) {
			p.composition = LabelCompositions.deepCopy(originComp);
		}
		p.globals = LabelGlobals.copy(originGlobals != null ? originGlobals : new LabelGlobals());
		p.lastModifiedMs = System.currentTimeMillis();
		save();
		return true;
	}

	private static boolean ensureAtLeastOneVisible() {
		if (MY_PRESETS.isEmpty()) {
			return false;
		}
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && p.visibleInLists && !isBlockOnlyPreset(p)) {
				return false;
			}
		}
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && !isBlockOnlyPreset(p)) {
				p.visibleInLists = true;
				p.lastModifiedMs = System.currentTimeMillis();
				return true;
			}
		}
		return false;
	}

	private static int visiblePresetCountExcept(String presetId) {
		int count = 0;
		for (LabelPreset p : MY_PRESETS) {
			if (isBlockOnlyPreset(p)) continue;
			if (p == null || !p.visibleInLists) continue;
			if (presetId != null && presetId.equals(p.id)) continue;
			count++;
		}
		return count;
	}

	private static int normalPresetCountExcept(String presetId) {
		int count = 0;
		for (LabelPreset p : MY_PRESETS) {
			if (p == null || isBlockOnlyPreset(p)) continue;
			if (presetId != null && presetId.equals(p.id)) continue;
			count++;
		}
		return count;
	}

	public static synchronized void save() {
		SaveMigration.ensureOldDataBackupIfNeeded();
		LabelPresetJsonCodec.write(getPath(), GSON, MY_PRESETS, FORMAT_VERSION, LOGGER);
	}
}
