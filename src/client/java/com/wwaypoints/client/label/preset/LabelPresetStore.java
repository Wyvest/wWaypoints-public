package com.wwaypoints.client.label.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.SaveMigration;
import com.wwaypoints.client.AtomicJsonFile;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.WaypointsClient;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Mth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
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
	private static int loadedFormatVersion = FORMAT_VERSION;
	private static final List<LabelPreset> MY_PRESETS = new ArrayList<>();

	private LabelPresetStore() {
	}

	public static synchronized void resetForTests() {
		loaded = false;
		loadedFormatVersion = FORMAT_VERSION;
		MY_PRESETS.clear();
	}

	public static synchronized void clearCacheForFactoryReset() {
		loaded = false;
		loadedFormatVersion = FORMAT_VERSION;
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
					readFromJson(root.getAsJsonObject());
				}
			} catch (Exception e) {
				LOGGER.warn("Failed to read label presets file {}", readPath, e);
				Path bak = readPath.resolveSibling(readPath.getFileName().toString() + ".bak");
				if (Files.exists(bak)) {
					try (BufferedReader reader = Files.newBufferedReader(bak)) {
						JsonElement root = GSON.fromJson(reader, JsonElement.class);
						if (root != null && root.isJsonObject()) {
							readFromJson(root.getAsJsonObject());
						}
					} catch (Exception ignored) {
					}
				}
			}
		}
		boolean installShippingDefaults = !presetFileExists || loadedFromLegacyPath;
		boolean migrated = normalizeLegacyDefaultPresetCopies();
		bootstrapDefaultsIfEmpty(installShippingDefaults);
		for (LabelPreset p : MY_PRESETS) {
			if (p != null && p.composition != null) {
				LabelCompositions.migrate(p.composition);
			}
			if (p != null && (p.builtInId == null || p.builtInId.isBlank())) {
				BuiltInPresets.Definition def = builtInDefinitionForUntouchedNameCopy(p);
				if (def != null) {
					p.builtInId = def.builtInId();
					migrated = true;
				}
			}
			if (p != null && p.globals == null) {
				p.globals = p.builtInId != null ? BuiltInPresets.globalsFor(p.builtInId) : new LabelGlobals();
				migrated = true;
			}
			if (p != null && upgradeOldModernDefault(p)) {
				migrated = true;
			}
			if (ensureOrigin(p)) {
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

	private static boolean ensureOrigin(LabelPreset p) {
		if (p == null) return false;
		boolean changed = false;
		if ((p.originBuiltInId == null || p.originBuiltInId.isBlank()) && p.builtInId != null && !p.builtInId.isBlank()) {
			p.originBuiltInId = p.builtInId;
			changed = true;
		}
		if (p.originComposition != null) {
			LabelCompositions.migrate(p.originComposition);
		}
		if (p.originComposition == null) {
			LabelComposition origin = null;
			if (p.originBuiltInId != null && !p.originBuiltInId.isBlank()) {
				origin = BuiltInPresets.compositionFor(p.originBuiltInId);
			}
			if (origin == null && p.composition != null) {
				origin = p.composition;
			}
			p.originComposition = origin != null ? LabelCompositions.deepCopy(origin) : null;
			changed = true;
		}
		if (p.originGlobals == null) {
			LabelGlobals origin = null;
			if (p.originBuiltInId != null && !p.originBuiltInId.isBlank()) {
				origin = BuiltInPresets.globalsFor(p.originBuiltInId);
			}
			if (origin == null && p.globals != null) {
				origin = p.globals;
			}
			p.originGlobals = LabelGlobals.copy(origin != null ? origin : new LabelGlobals());
			changed = true;
		}
		return changed;
	}

	private static void setBuiltInOrigin(LabelPreset p, BuiltInPresets.Definition def) {
		if (p == null || def == null) return;
		p.originBuiltInId = def.builtInId();
		p.originPresetId = null;
		p.originComposition = LabelCompositions.deepCopy(def.factory().get());
		p.originGlobals = LabelGlobals.copy(def.globalsFactory().get());
	}

	private static void setSelfOrigin(LabelPreset p) {
		if (p == null) return;
		p.originBuiltInId = null;
		p.originPresetId = null;
		p.originComposition = p.composition != null ? LabelCompositions.deepCopy(p.composition) : null;
		p.originGlobals = LabelGlobals.copy(p.globals != null ? p.globals : new LabelGlobals());
	}

	private static boolean normalizeLegacyDefaultPresetCopies() {
		boolean changed = false;
		for (LabelPreset p : MY_PRESETS) {
			if (upgradeOldModernDefault(p)) {
				changed = true;
			}
		}
		return changed;
	}

	/**
	 * If {@code preset} is an unmodified copy of the pre-overhaul "Modern Text" / "Modern Icon"
	 * built-in (i.e., its composition exactly matches the old factory output), rewrite it to the
	 * current factory's composition. Returns true if the preset was changed.
	 *
	 * <p>Users who edited their default presets are left alone — only pristine copies are upgraded
	 * so the Library re-skin doesn't quietly stomp customizations.
	 */
	private static boolean upgradeOldModernDefault(LabelPreset p) {
		if (p == null) return false;
		String targetBuiltInId = modernBuiltInIdForLegacyDefault(p);
		if (targetBuiltInId == null) return false;
		LabelComposition oldComp = oldModernCompositionFor(p.builtInId);
		if (oldComp == null) return false;
		if (!LabelCompositions.equals(p.composition, oldComp)) return false;
		BuiltInPresets.Definition def = BuiltInPresets.find(targetBuiltInId);
		if (def == null) return false;
		p.builtInId = def.builtInId();
		p.composition = def.factory().get();
		p.globals = def.globalsFactory().get();
		setBuiltInOrigin(p, def);
		p.lastModifiedMs = System.currentTimeMillis();
		return true;
	}

	private static String modernBuiltInIdForLegacyDefault(LabelPreset p) {
		if (p == null) return null;
		String builtInId = p.builtInId != null ? p.builtInId.trim() : "";
		if ("default.icon".equals(builtInId) || "builtin.icon".equals(builtInId)) return "builtin.icon";
		if ("default.text".equals(builtInId) || "builtin.text".equals(builtInId)) return "builtin.text";
		return null;
	}

	private static LabelComposition oldModernCompositionFor(String builtInId) {
		if ("default.text".equals(builtInId) || "builtin.text".equals(builtInId)) return buildOldModernText();
		if ("default.icon".equals(builtInId) || "builtin.icon".equals(builtInId)) return buildOldModernIcon();
		return null;
	}

	private static LabelComposition buildOldModernText() {
		LabelComposition c = new LabelComposition();
		com.wwaypoints.client.label.compose.TextElement text = new com.wwaypoints.client.label.compose.TextElement();
		text.visible = true;
		text.source = com.wwaypoints.client.label.compose.TextElement.Source.WAYPOINT_NAME;
		text.scale = 1.0f;
		text.style.opacityPercent = 90;
		text.style.paddingPercent = 8;
		text.style.backgroundEnabled = false;
		text.style.shadowEnabled = true;
		text.style.shadowOpacityPercent = 70;
		c.text = text;
		com.wwaypoints.client.label.compose.DistanceElement dist = new com.wwaypoints.client.label.compose.DistanceElement();
		dist.visible = true;
		dist.alwaysShow = true;
		dist.scale = 0.7f;
		dist.style.opacityPercent = 80;
		dist.style.paddingPercent = 6;
		dist.style.backgroundEnabled = false;
		dist.style.shadowEnabled = true;
		dist.style.shadowOpacityPercent = 70;
		c.distance = dist;
		c.layerOrder.clear();
		c.layerOrder.add("text");
		c.layerOrder.add("distance");
		return c;
	}

	private static LabelComposition buildOldModernIcon() {
		LabelComposition c = new LabelComposition();
		com.wwaypoints.client.label.compose.IconElement icon = new com.wwaypoints.client.label.compose.IconElement();
		icon.visible = true;
		icon.source = com.wwaypoints.client.label.compose.IconElement.Source.BLOCK;
		icon.iconId = "minecraft:grass_block";
		icon.scale = 1.0f;
		icon.squareBackground = true;
		icon.style.opacityPercent = 90;
		icon.style.paddingPercent = 10;
		icon.style.backgroundEnabled = false;
		icon.style.shadowEnabled = true;
		icon.style.shadowOpacityPercent = 70;
		c.icon = icon;
		com.wwaypoints.client.label.compose.DistanceElement dist = new com.wwaypoints.client.label.compose.DistanceElement();
		dist.visible = true;
		dist.alwaysShow = true;
		dist.scale = 0.65f;
		dist.style.opacityPercent = 80;
		dist.style.paddingPercent = 6;
		dist.style.backgroundEnabled = false;
		dist.style.shadowEnabled = true;
		dist.style.shadowOpacityPercent = 70;
		c.distance = dist;
		c.layerOrder.clear();
		c.layerOrder.add("icon");
		c.layerOrder.add("distance");
		return c;
	}

	private static void readFromJson(JsonObject obj) {
		int ver = obj.has("formatVersion") ? obj.get("formatVersion").getAsInt() : FORMAT_VERSION;
		loadedFormatVersion = ver;
		if (ver > FORMAT_VERSION) {
			LOGGER.warn("Label presets file is from a newer format version ({}); attempting best-effort load.", ver);
		}
		if (obj.has("myPresets") && obj.get("myPresets").isJsonArray()) {
			JsonArray arr = obj.getAsJsonArray("myPresets");
			for (JsonElement el : arr) {
				if (!el.isJsonObject()) continue;
				try {
					LabelPreset p = GSON.fromJson(el, LabelPreset.class);
					if (p != null && p.id != null && !p.id.isBlank()) {
						MY_PRESETS.add(p);
					}
				} catch (Exception ignored) {
				}
			}
		}
		// Older save files included a "library.installed" tracking list — silently ignored now.
	}

	private static void bootstrapDefaultsIfEmpty(boolean installShippingDefaults) {
		if (MY_PRESETS.isEmpty() && installShippingDefaults) {
			for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
				useBuiltInNoSave(bid);
			}
			save();
		}
		boolean changed = removeRetiredDevPresetCopies();
		if (MY_PRESETS.isEmpty() && installShippingDefaults) {
			for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
				useBuiltInNoSave(bid);
			}
			changed = true;
		}
		if (installShippingDefaults) {
			changed |= orderDefaultInstalledFirst();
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
			if (isUntouchedBuiltInCopy(sameName, def)) {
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

	private static boolean removeRetiredDevPresetCopies() {
		boolean changed = false;
		for (int i = MY_PRESETS.size() - 1; i >= 0; i--) {
			LabelPreset p = MY_PRESETS.get(i);
			if (p == null) {
				MY_PRESETS.remove(i);
				changed = true;
				continue;
			}
			String name = p.name != null ? p.name.trim() : "";
			String bid = p.builtInId != null ? p.builtInId.trim() : "";
			if (BuiltInPresets.RETIRED_BUILTIN_IDS.contains(bid)
				|| name.equalsIgnoreCase("Small")
				|| name.equalsIgnoreCase("Medium")
				|| name.equalsIgnoreCase("Big")) {
				MY_PRESETS.remove(i);
				changed = true;
			}
		}
		return changed;
	}

	private static boolean removeOldFallbackPresetCopies() {
		boolean changed = false;
		for (int i = MY_PRESETS.size() - 1; i >= 0; i--) {
			LabelPreset p = MY_PRESETS.get(i);
			if (!isOldFallbackPresetCopy(p)) {
				continue;
			}
			MY_PRESETS.remove(i);
			changed = true;
		}
		return changed;
	}

	private static boolean isOldFallbackPresetCopy(LabelPreset p) {
		if (p == null || p.builtInId == null || p.name == null) {
			return false;
		}
		String bid = p.builtInId.trim();
		String name = p.name.trim();
		if (!(("builtin.icon".equals(bid) && name.matches("(?i)Icon( \\([0-9]+\\))?"))
			|| ("builtin.text".equals(bid) && name.matches("(?i)Text( \\([0-9]+\\))?")))) {
			return false;
		}
		LabelComposition builtInComposition = BuiltInPresets.compositionFor(bid);
		LabelGlobals builtInGlobals = BuiltInPresets.globalsFor(bid);
		return LabelCompositions.equals(p.composition, builtInComposition) && LabelGlobals.equals(p.globals, builtInGlobals);
	}

	private static boolean normalizeBuiltInPresetCopies() {
		boolean changed = false;
		for (LabelPreset p : MY_PRESETS) {
			BuiltInPresets.Definition def = builtInDefinitionForPreset(p);
			if (p == null || def == null) {
				continue;
			}
			if (!isUntouchedBuiltInCopy(p, def)) {
				continue;
			}
			LabelComposition freshComposition = def.factory().get();
			LabelGlobals freshGlobals = def.globalsFactory().get();
			boolean presetChanged = false;
			if (!def.builtInId().equals(p.builtInId)) {
				p.builtInId = def.builtInId();
				presetChanged = true;
			}
			if (!LabelCompositions.equals(p.composition, freshComposition)) {
				p.composition = freshComposition;
				presetChanged = true;
			}
			if (!LabelGlobals.equals(p.globals, freshGlobals)) {
				p.globals = freshGlobals;
				presetChanged = true;
			}
			if (presetChanged) {
				p.lastModifiedMs = System.currentTimeMillis();
				changed = true;
			}
		}
		return changed;
	}

	private static BuiltInPresets.Definition builtInDefinitionForPreset(LabelPreset p) {
		if (p == null) {
			return null;
		}
		BuiltInPresets.Definition def = p.builtInId != null ? BuiltInPresets.find(p.builtInId) : null;
		if (def != null) {
			return def;
		}
		return builtInDefinitionForUntouchedNameCopy(p);
	}

	private static BuiltInPresets.Definition builtInDefinitionForUntouchedNameCopy(LabelPreset p) {
		String builtInId = p != null ? builtInIdForDisplayName(p.name) : null;
		BuiltInPresets.Definition def = builtInId != null ? BuiltInPresets.find(builtInId) : null;
		return isUntouchedBuiltInCopy(p, def) ? def : null;
	}

	private static boolean isUntouchedBuiltInCopy(LabelPreset p, BuiltInPresets.Definition def) {
		if (p == null || def == null) {
			return false;
		}
		LabelComposition freshComposition = def.factory().get();
		LabelGlobals freshGlobals = def.globalsFactory().get();
		LabelGlobals globals = p.globals != null ? p.globals : freshGlobals;
		return LabelCompositions.equals(p.composition, freshComposition)
			&& LabelGlobals.equals(globals, freshGlobals);
	}

	private static boolean orderDefaultInstalledFirst() {
		boolean changed = false;
		int insertAt = 0;
		for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
			LabelPreset preset = findByBuiltInIdNoLoad(bid);
			if (preset == null) continue;
			int current = MY_PRESETS.indexOf(preset);
			if (current >= 0 && current != insertAt) {
				MY_PRESETS.remove(current);
				MY_PRESETS.add(insertAt, preset);
				changed = true;
			}
			insertAt++;
		}
		return changed;
	}

	/**
	 * One-shot wipe: clears every saved My Preset and reinstalls the current shipping defaults.
	 * Called by the {@code presetsMigratedToSizes} flag in ModConfig.
	 */
	public static synchronized void resetToShippingDefaults() {
		ensureLoaded();
		MY_PRESETS.clear();
		for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
			useBuiltInNoSave(bid);
		}
		save();
	}

	/**
	 * Targeted, NON-destructive migration: walks My Presets and, for any entry matching a
	 * current built-in, overwrites ONLY its scale-curve fields with the current shipping values.
	 * Composition and per-element scales are left alone.
	 */
	public static synchronized void retuneScaleCurvesFromBuiltIns() {
		ensureLoaded();
		if (normalizeBuiltInPresetCopies()) {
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
				def = builtInDefinitionForUntouchedNameCopy(p);
			}
			if (def == null) continue;
			if (!isUntouchedBuiltInCopy(p, def)) continue;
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
		BuiltInPresets.Definition def = BuiltInPresets.find(builtInId);
		if (def == null) return null;
		String normalized = normalizePresetName(name);
		if (normalized.isEmpty()) {
			normalized = uniquePresetName(def.displayName());
		}
		LabelPreset p = new LabelPreset(
			UUID.randomUUID().toString(),
			normalized,
			def.builtInId(),
			def.factory().get(),
			def.globalsFactory().get()
		);
		setBuiltInOrigin(p, def);
		MY_PRESETS.add(p);
		save();
		return p;
	}

	public static synchronized LabelPreset duplicatePreset(String sourcePresetId, String name) {
		ensureLoaded();
		LabelPreset source = findById(sourcePresetId);
		if (source == null) return null;
		if (isBlockOnlyPreset(source)) return null;
		String normalized = normalizePresetName(name);
		if (normalized.isEmpty()) {
			normalized = suggestedCopyName(source);
		}
		LabelPreset copy = new LabelPreset(
			UUID.randomUUID().toString(),
			normalized,
			source.builtInId,
			source.composition != null ? LabelCompositions.deepCopy(source.composition) : new LabelComposition(),
			LabelGlobals.copy(source.globals != null ? source.globals : new LabelGlobals())
		);
		copy.visibleInLists = source.visibleInLists;
		copy.blockRender = source.blockRender;
		copy.blockThroughWalls = source.blockThroughWalls;
		copy.outlineOpacityPercent = source.outlineOpacityPercent;
		copy.fillOpacityPercent = source.fillOpacityPercent;
		copy.outlineThickness = source.outlineThickness;
		copy.colorRule = source.colorRule != null ? source.colorRule : ModConfig.DefaultColorRule.RANDOM;
		copy.fixedColorRgb = source.fixedColorRgb;
		copy.originBuiltInId = source.originBuiltInId;
		copy.originPresetId = source.id;
		copy.originComposition = source.originComposition != null
			? LabelCompositions.deepCopy(source.originComposition)
			: (source.composition != null ? LabelCompositions.deepCopy(source.composition) : null);
		copy.originGlobals = LabelGlobals.copy(source.originGlobals != null ? source.originGlobals : (source.globals != null ? source.globals : new LabelGlobals()));
		ensureOrigin(copy);
		MY_PRESETS.add(copy);
		save();
		return copy;
	}

	public static synchronized LabelPreset importPreset(
		String name,
		String sourceBuiltInId,
		LabelComposition composition,
		LabelGlobals globals,
		boolean blockRender,
		boolean visibleInLists,
		boolean blockThroughWalls,
		int outlineOpacityPercent,
		int fillOpacityPercent,
		Float outlineThickness,
		ModConfig.DefaultColorRule colorRule,
		int fixedColorRgb,
		String originBuiltInId,
		String originPresetId,
		LabelComposition originComposition,
		LabelGlobals originGlobals
	) {
		ensureLoaded();
		String normalized = normalizePresetName(name);
		if (normalized.isEmpty()) {
			normalized = "Imported Preset";
		}
		normalized = uniquePresetName(normalized);
		LabelComposition importedComposition = composition != null ? LabelCompositions.deepCopy(composition) : new LabelComposition();
		LabelCompositions.migrate(importedComposition);
		LabelPreset p = new LabelPreset(
			UUID.randomUUID().toString(),
			normalized,
			sourceBuiltInId != null && !sourceBuiltInId.isBlank() ? sourceBuiltInId : null,
			importedComposition,
			globals != null ? LabelGlobals.copy(globals) : new LabelGlobals()
		);
		p.blockRender = blockRender;
		p.visibleInLists = visibleInLists;
		p.blockThroughWalls = blockThroughWalls;
		p.outlineOpacityPercent = outlineOpacityPercent;
		p.fillOpacityPercent = fillOpacityPercent;
		p.outlineThickness = outlineThickness != null && Float.isFinite(outlineThickness) ? outlineThickness : null;
		p.colorRule = colorRule != null && colorRule != ModConfig.DefaultColorRule.INHERIT ? colorRule : ModConfig.DefaultColorRule.RANDOM;
		p.fixedColorRgb = fixedColorRgb & 0xFFFFFF;
		p.originBuiltInId = originBuiltInId != null && !originBuiltInId.isBlank() ? originBuiltInId : null;
		p.originPresetId = originPresetId != null && !originPresetId.isBlank() ? originPresetId : null;
		p.originComposition = originComposition != null ? LabelCompositions.deepCopy(originComposition) : null;
		if (p.originComposition != null) {
			LabelCompositions.migrate(p.originComposition);
		}
		p.originGlobals = originGlobals != null ? LabelGlobals.copy(originGlobals) : null;
		ensureOrigin(p);
		MY_PRESETS.add(p);
		save();
		return p;
	}

	private static LabelPreset useBuiltInNoSave(String builtInId) {
		BuiltInPresets.Definition def = BuiltInPresets.find(builtInId);
		if (def == null) return null;
		String name = uniquePresetName(def.displayName());
		LabelPreset p = new LabelPreset(
			UUID.randomUUID().toString(),
			name,
			def.builtInId(),
			def.factory().get(),
			def.globalsFactory().get()
		);
		setBuiltInOrigin(p, def);
		MY_PRESETS.add(p);
		return p;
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
				ensureOrigin(p);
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

	public static synchronized boolean repairDefaultPresetId(ModConfig.TypeDefaults defaults, String fallbackPresetId, boolean replaceSimpleBuiltIn) {
		if (defaults == null) {
			return false;
		}
		ensureLoaded();
		LabelPreset current = defaults.defaultLabelPresetId != null && !defaults.defaultLabelPresetId.isBlank()
			? findById(defaults.defaultLabelPresetId)
			: null;
		boolean needsRepair = current == null || (replaceSimpleBuiltIn && "builtin.simple".equals(current.builtInId));
		if (!needsRepair) {
			return false;
		}
		String fallback = fallbackPresetId != null && !fallbackPresetId.isBlank() && findById(fallbackPresetId) != null
			? fallbackPresetId
			: defaultPresetId();
		if (fallback == null || fallback.isBlank() || fallback.equals(defaults.defaultLabelPresetId)) {
			return false;
		}
		defaults.defaultLabelPresetId = fallback;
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
		setSelfOrigin(p);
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
	public static float interpolateAnchorPx(int[] distances, int[] sizes, double d) {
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
	public static CurveParams effectiveCurveFor(com.wwaypoints.client.Waypoint waypoint, com.wwaypoints.client.ModConfig cfg) {
		LabelGlobals g = null;
		ModConfig.HopliteAppearance special = specialAppearanceFor(waypoint, cfg);
		if (special != null && special.labelGlobals != null && (waypoint == null || !waypoint.hasLabelGlobals())) {
			g = special.labelGlobals;
		}
		if (g == null && waypoint != null && waypoint.hasSourcePresetId()) {
			g = getGlobalsForPresetId(waypoint.getSourcePresetId());
		}
		if (g == null && waypoint != null && waypoint.hasLabelGlobals()) {
			g = waypoint.getLabelGlobals();
		}
		if (g == null) {
			g = defaultGlobalsForWaypoint(waypoint, cfg);
		}
		if (g != null) {
			return new CurveParams(g.scaleExp, g.scaleRefDistance, g.scaleMinPx, g.scaleMaxPx, g.scaleSizeAdaptStrength, g.scaleNearClamp,
				g.scaleAnchorDistances, g.scaleAnchorSizes);
		}
		if (cfg != null) {
			return new CurveParams(cfg.waypointScaleExponent, cfg.labelScaleRefDistance, cfg.labelIconMinPx, cfg.labelIconMaxPx, cfg.labelSizeAdaptStrength, cfg.labelScaleNearClamp, null, null);
		}
		return new CurveParams(0.30, 5.0, 4, 26, 0.0, false, null, null);
	}

	public static LabelComposition effectiveComposition(com.wwaypoints.client.Waypoint waypoint, com.wwaypoints.client.ModConfig cfg) {
		if (waypoint != null && waypoint.hasLabelComposition()) {
			return waypoint.getLabelComposition();
		}
		ModConfig.HopliteAppearance special = specialAppearanceFor(waypoint, cfg);
		if (special != null && special.labelComposition != null) {
			return special.labelComposition;
		}
		if (waypoint != null && waypoint.hasSourcePresetId()) {
			LabelComposition preset = getCompositionForPresetId(waypoint.getSourcePresetId());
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

	public static LabelGlobals effectiveGlobals(com.wwaypoints.client.Waypoint waypoint) {
		if (waypoint != null && waypoint.hasLabelGlobals()) {
			return waypoint.getLabelGlobals();
		}
		ModConfig.HopliteAppearance special = specialAppearanceFor(waypoint, WaypointsClient.getConfig());
		if (special != null && special.labelGlobals != null) {
			return special.labelGlobals;
		}
		if (waypoint != null && waypoint.hasSourcePresetId()) {
			return getGlobalsForPresetId(waypoint.getSourcePresetId());
		}
		ModConfig cfg = WaypointsClient.getConfig();
		LabelGlobals defaultPresetGlobals = defaultGlobalsForWaypoint(waypoint, cfg);
		if (defaultPresetGlobals != null) {
			return defaultPresetGlobals;
		}
		return null;
	}

	private static LabelComposition defaultCompositionForWaypoint(Waypoint waypoint, ModConfig cfg) {
		String presetId = defaultPresetIdForWaypoint(waypoint, cfg);
		return presetId != null ? getCompositionForPresetId(presetId) : null;
	}

	private static LabelGlobals defaultGlobalsForWaypoint(Waypoint waypoint, ModConfig cfg) {
		String presetId = defaultPresetIdForWaypoint(waypoint, cfg);
		return presetId != null ? getGlobalsForPresetId(presetId) : null;
	}

	public static String defaultPresetIdForWaypoint(Waypoint waypoint, ModConfig cfg) {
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
		if (presetId == null || presetId.isBlank() || findById(presetId) == null) {
			return null;
		}
		return presetId;
	}

	private static ModConfig.HopliteAppearance specialAppearanceFor(Waypoint waypoint, ModConfig cfg) {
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
		JsonObject root = new JsonObject();
		root.addProperty("formatVersion", FORMAT_VERSION);
		root.add("myPresets", GSON.toJsonTree(MY_PRESETS));
		AtomicJsonFile.write(getPath(), GSON, root, LOGGER, "label presets");
	}
}
