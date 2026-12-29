package com.wwaypoints.client.screen;


import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointSaveManagement;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.WaypointsClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class PresetDeletionService {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private PresetDeletionService() {
	}
	static List<LabelPreset> replacementPresetsFor(LabelPreset preset) {
		ArrayList<LabelPreset> out = new ArrayList<>();
		for (LabelPreset p : LabelPresetStore.myPresets()) {
			if (p == null || p.id == null) continue;
			if (preset != null && p.id.equals(preset.id)) continue;
			out.add(p);
		}
		out.sort((a, b) -> Integer.compare(bestFitRemapScore(preset, b), bestFitRemapScore(preset, a)));
		return out;
	}

	static int bestFitRemapScore(LabelPreset deleted, LabelPreset candidate) {
		if (deleted == null || candidate == null) return 0;
		LabelComposition source = deleted.composition;
		LabelComposition target = candidate.composition;
		int score = 0;
		int sourcePrimary = primaryElementKind(source);
		int targetPrimary = primaryElementKind(target);
		if (sourcePrimary != 0 && sourcePrimary == targetPrimary) score += 1000;
		score += 140 * sharedVisibleElementCount(source, target);
		score -= 90 * missingVisibleElementCount(source, target);
		score -= 35 * extraVisibleElementCount(source, target);
		boolean sourceColored = compositionUsesWaypointColor(source);
		boolean targetColored = compositionUsesWaypointColor(target);
		if (sourceColored == targetColored) {
			score += 260;
		} else if (sourcePrimary == targetPrimary) {
			score -= 70;
		}
		if (visibleText(source) == visibleText(target)) score += 80;
		if (visibleIcon(source) == visibleIcon(target)) score += 80;
		if (visibleDistance(source) == visibleDistance(target)) score += 40;
		if (visibleShape(source) == visibleShape(target)) score += 30;
		return score;
	}

	static int primaryElementKind(LabelComposition composition) {
		if (visibleText(composition)) return 1;
		if (visibleIcon(composition)) return 2;
		if (visibleShape(composition)) return 3;
		if (visibleDistance(composition)) return 4;
		return 0;
	}

	static int sharedVisibleElementCount(LabelComposition a, LabelComposition b) {
		int count = 0;
		if (visibleIcon(a) && visibleIcon(b)) count++;
		if (visibleText(a) && visibleText(b)) count++;
		if (visibleDistance(a) && visibleDistance(b)) count++;
		if (visibleShape(a) && visibleShape(b)) count++;
		return count;
	}

	static int missingVisibleElementCount(LabelComposition source, LabelComposition target) {
		int count = 0;
		if (visibleIcon(source) && !visibleIcon(target)) count++;
		if (visibleText(source) && !visibleText(target)) count++;
		if (visibleDistance(source) && !visibleDistance(target)) count++;
		if (visibleShape(source) && !visibleShape(target)) count++;
		return count;
	}

	static int extraVisibleElementCount(LabelComposition source, LabelComposition target) {
		int count = 0;
		if (!visibleIcon(source) && visibleIcon(target)) count++;
		if (!visibleText(source) && visibleText(target)) count++;
		if (!visibleDistance(source) && visibleDistance(target)) count++;
		if (!visibleShape(source) && visibleShape(target)) count++;
		return count;
	}

	static boolean visibleIcon(LabelComposition composition) {
		return composition != null && composition.icon != null && composition.icon.visible;
	}

	static boolean visibleText(LabelComposition composition) {
		return composition != null && composition.text != null && composition.text.visible;
	}

	static boolean visibleDistance(LabelComposition composition) {
		return composition != null && composition.distance != null && composition.distance.visible;
	}

	static boolean visibleShape(LabelComposition composition) {
		return composition != null && composition.shape != null && composition.shape.visible;
	}

	static boolean compositionUsesWaypointColor(LabelComposition composition) {
		if (composition == null) return false;
		return styleUsesWaypointColor(composition.icon != null ? composition.icon.style : null)
			|| styleUsesWaypointColor(composition.text != null ? composition.text.style : null)
			|| styleUsesWaypointColor(composition.distance != null ? composition.distance.style : null)
			|| styleUsesWaypointColor(composition.shape != null ? composition.shape.style : null);
	}

	static boolean styleUsesWaypointColor(com.wwaypoints.client.label.compose.ElementStyle style) {
		return style != null && (style.coloredFill || style.coloredOutline);
	}

	static boolean presetMatchesOrigin(LabelPreset preset) {
		if (preset == null) return true;
		LabelComposition originComp = LabelPresetStore.originCompositionForPreset(preset);
		LabelGlobals originGlobals = LabelPresetStore.originGlobalsForPreset(preset);
		if (originComp != null || originGlobals != null) {
			boolean compMatches = originComp == null || LabelCompositions.equalsPresetOrigin(preset.composition, originComp);
			boolean globalsMatches = originGlobals == null || LabelGlobals.equals(preset.globals, originGlobals);
			return compMatches && globalsMatches;
		}
		LabelComposition builtInComp = LabelPresetStore.builtInCompositionForPreset(preset);
		LabelGlobals builtInGlobals = LabelPresetStore.builtInGlobalsForPreset(preset);
		boolean compMatches = builtInComp == null || LabelCompositions.equalsPresetOrigin(preset.composition, builtInComp);
		boolean globalsMatches = builtInGlobals == null || LabelGlobals.equals(preset.globals, builtInGlobals);
		return compMatches && globalsMatches;
	}

	static int visiblePresetCount(List<LabelPreset> presets) {
		int count = 0;
		if (presets == null) return 0;
		for (LabelPreset p : presets) {
			if (p != null && p.visibleInLists) count++;
		}
		return count;
	}

	static void applyDeletion(LabelPreset preset, LabelPreset replacement) {
		if (preset == null || preset.id == null) return;
		// Check before touching waypoints, saves or settings; a refused deletion must change nothing.
		if (!LabelPresetStore.canDeletePreset(preset.id)) {
			WaypointsClient.toast("At least one label preset must exist.");
			return;
		}
		String replacementId = replacement != null ? replacement.id : "";
		try {
			if (WaypointsClient.waypointManager != null) {
				boolean changedLiveWaypoints = false;
				for (Waypoint wp : WaypointsClient.waypointManager.getInternal()) {
					if (wp == null || !preset.id.equals(wp.getSourcePresetId())) continue;
					if (replacementId != null && !replacementId.isBlank()) {
						IconElement remapIcon = effectiveRemapIcon(wp, preset);
						clearStaleRemappedWaypointCustomizations(wp, preset);
						wp.setSourcePresetId(replacementId);
						preserveRemappedIconSource(wp, replacement, remapIcon);
						changedLiveWaypoints = true;
					} else {
						boolean customized = LabelPresetStore.waypointHasExactCustomStyle(wp, preset);
						wp.clearSourcePresetId();
						changedLiveWaypoints = true;
						if (!customized) {
							wp.clearLabelComposition();
							wp.clearLabelGlobals();
						}
					}
				}
				if (changedLiveWaypoints) {
					WaypointsClient.saveWaypoints();
				}
			}
		} catch (Throwable ignored) {
		}
		if (replacementId != null && !replacementId.isBlank()) {
			replacePresetReferencesInAllSaves(preset, replacement);
		}
		var cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			boolean configChanged = false;
			String newConfigPresetId = replacementId != null ? replacementId : "";
			if (preset.id.equals(cfg.activeLabelPresetId)) {
				cfg.activeLabelPresetId = newConfigPresetId;
				configChanged = true;
			}
			if (configChanged) {
				WaypointsClient.saveConfig();
			}
		}
		LabelPresetStore.deletePreset(preset.id);
	}

	static PresetDeleteConfirmScreen.AffectCounts countAffectedWaypoints(LabelPreset preset) {
		int currentWorld = 0;
		int otherWorlds = 0;
		try {
			if (preset == null || preset.id == null) {
				return new PresetDeleteConfirmScreen.AffectCounts(0, 0);
			}
			ReferenceCounts live = countLivePresetReferences(preset);
			currentWorld += live.total();
			Path activeSavePath = activeWaypointSavePath();
			for (Path path : waypointSaveFiles()) {
				if (samePath(path, activeSavePath)) {
					continue;
				}
				ReferenceCounts c = countPresetReferencesInFile(path, preset);
				int total = c.total();
				if (total <= 0) {
					continue;
				}
				if (isCurrentWorldSaveFile(path)) {
					currentWorld += total;
				} else {
					otherWorlds += total;
				}
			}
		} catch (Throwable ignored) {
		}
		return new PresetDeleteConfirmScreen.AffectCounts(currentWorld, otherWorlds);
	}

	record ReferenceCounts(int pristine, int customized) {
		int total() {
			return pristine + customized;
		}
	}

	static ReferenceCounts countLivePresetReferences(LabelPreset preset) {
		if (preset == null || preset.id == null || WaypointsClient.waypointManager == null) {
			return new ReferenceCounts(0, 0);
		}
		int pristine = 0;
		int customized = 0;
		try {
			for (Waypoint wp : WaypointsClient.waypointManager.getInternal()) {
				if (wp == null || !preset.id.equals(wp.getSourcePresetId())) continue;
				if (LabelPresetStore.waypointHasExactCustomStyle(wp, preset)) customized++;
				else pristine++;
			}
		} catch (Throwable ignored) {
		}
		return new ReferenceCounts(pristine, customized);
	}

	static void clearStaleRemappedWaypointCustomizations(Waypoint waypoint, LabelPreset deletedPreset) {
		if (waypoint == null || deletedPreset == null) return;
		if (waypoint.hasLabelComposition() && compositionMatchesDeletedPresetForRemap(waypoint.getLabelComposition(), deletedPreset)) {
			waypoint.clearLabelComposition();
		}
		if (waypoint.hasLabelGlobals() && LabelGlobals.equals(waypoint.getLabelGlobals(), deletedPreset.globals)) {
			waypoint.clearLabelGlobals();
		}
	}

	static IconElement effectiveRemapIcon(Waypoint waypoint, LabelPreset deletedPreset) {
		if (waypoint != null && waypoint.hasLabelComposition()) {
			LabelComposition comp = waypoint.getLabelComposition();
			if (comp != null && comp.icon != null) {
				return comp.icon;
			}
		}
		return deletedPreset != null && deletedPreset.composition != null ? deletedPreset.composition.icon : null;
	}

	static void preserveRemappedIconSource(Waypoint waypoint, LabelPreset replacement, IconElement sourceIcon) {
		if (waypoint == null || replacement == null || replacement.composition == null || replacement.composition.icon == null || sourceIcon == null) {
			return;
		}
		LabelComposition custom = waypoint.hasLabelComposition() && waypoint.getLabelComposition() != null
			? LabelCompositions.deepCopy(waypoint.getLabelComposition())
			: LabelCompositions.deepCopy(replacement.composition);
		if (custom == null || custom.icon == null) {
			return;
		}
		copyIconSourceAndSubsource(sourceIcon, custom.icon);
		if (LabelCompositions.equals(custom, replacement.composition)) {
			waypoint.clearLabelComposition();
		} else {
			waypoint.setLabelComposition(custom);
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		}
	}

	static void copyIconSourceAndSubsource(IconElement from, IconElement to) {
		if (from == null || to == null) return;
		to.source = from.source != null ? from.source : IconElement.Source.FIRST_LETTER;
		to.iconId = from.iconId != null ? from.iconId : "";
		to.customIconFile = from.customIconFile != null ? from.customIconFile : "";
	}

	static boolean compositionMatchesDeletedPresetForRemap(LabelComposition composition, LabelPreset deletedPreset) {
		if (composition == null || deletedPreset == null || deletedPreset.composition == null) return false;
		return LabelCompositions.equals(composition, deletedPreset.composition)
			|| LabelCompositions.equalsIgnoringIconSource(composition, deletedPreset.composition);
	}

	static List<Path> waypointSaveFiles() {
		// A save still waiting to be written would otherwise be read in its old state and then lost.
		WaypointStorage.flushPendingSaves();
		ArrayList<Path> out = new ArrayList<>();
		Set<Path> seen = new HashSet<>();
		for (Path root : List.of(ModPaths.worldsRootDir(), ModPaths.worldsDir(), ModPaths.baseDir())) {
			if (!Files.isDirectory(root)) continue;
			try (var stream = Files.walk(root)) {
				stream
					.filter(Files::isRegularFile)
					.filter(PresetDeletionService::isWaypointJsonFile)
					.filter(path -> !WaypointSaveManagement.isArchived(path))
					.forEach(path -> {
						Path normalized = path.toAbsolutePath().normalize();
						if (seen.add(normalized)) out.add(normalized);
					});
			} catch (Exception ignored) {
			}
		}
		return out;
	}

	static Path activeWaypointSavePath() {
		try {
			String worldId = WaypointsClient.getCurrentWorldId();
			String dimensionId = WaypointsClient.getActiveDimensionId();
			if (worldId == null || worldId.isBlank()) {
				return null;
			}
			return WaypointStorage.getPathForDimensionId(worldId, dimensionId).toAbsolutePath().normalize();
		} catch (Throwable ignored) {
			return null;
		}
	}

	static boolean samePath(Path a, Path b) {
		if (a == null || b == null) {
			return false;
		}
		Path na = a.toAbsolutePath().normalize();
		Path nb = b.toAbsolutePath().normalize();
		if (na.equals(nb)) {
			return true;
		}
		try {
			return Files.exists(na) && Files.exists(nb) && Files.isSameFile(na, nb);
		} catch (Exception ignored) {
			return false;
		}
	}

	static boolean isCurrentWorldSaveFile(Path path) {
		if (path == null) {
			return false;
		}
		Path normalized = path.toAbsolutePath().normalize();
		WaypointStorage.WorldLocation location = WaypointStorage.getActiveLocation();
		if (location != null) {
			Path currentRoot = ModPaths.worldDir(location.kind(), location.safeName()).toAbsolutePath().normalize();
			if (normalized.startsWith(currentRoot)) {
				return true;
			}
		}
		String worldId = WaypointsClient.getCurrentWorldId();
		if (worldId == null || worldId.isBlank()) {
			return false;
		}
		Path legacyWorldsRoot = ModPaths.worldsDir().resolve(worldId).toAbsolutePath().normalize();
		if (normalized.startsWith(legacyWorldsRoot)) {
			return true;
		}
		Path legacyPerWorldRoot = ModPaths.baseDir().resolve(worldId).toAbsolutePath().normalize();
		if (normalized.startsWith(legacyPerWorldRoot)) {
			return true;
		}
		Path legacyFlatFile = ModPaths.baseDir().resolve(worldId + ".json").toAbsolutePath().normalize();
		return normalized.equals(legacyFlatFile);
	}

	static boolean isWaypointJsonFile(Path path) {
		if (path == null) return false;
		String name = path.getFileName().toString();
		if (!name.endsWith(".json") || name.endsWith(".tmp") || name.endsWith(".bak")) return false;
		for (Path part : path) {
			if ("backups".equalsIgnoreCase(part.toString()) || "config".equalsIgnoreCase(part.toString())) {
				return false;
			}
		}
		return true;
	}

	static ReferenceCounts countPresetReferencesInFile(Path path, LabelPreset preset) {
		try {
			JsonElement root = GSON.fromJson(Files.readString(path), JsonElement.class);
			return countPresetReferences(root, preset);
		} catch (Exception ignored) {
			return new ReferenceCounts(0, 0);
		}
	}

	static ReferenceCounts countPresetReferences(JsonElement root, LabelPreset preset) {
		if (root == null || preset == null || preset.id == null) return new ReferenceCounts(0, 0);
		int pristine = 0;
		int customized = 0;
		if (root.isJsonArray()) {
			for (JsonElement el : root.getAsJsonArray()) {
				ReferenceCounts c = countLegacyWaypointReference(el, preset);
				pristine += c.pristine();
				customized += c.customized();
			}
			return new ReferenceCounts(pristine, customized);
		}
		if (!root.isJsonObject()) return new ReferenceCounts(0, 0);
		JsonObject obj = root.getAsJsonObject();
		JsonArray arr = null;
		boolean v10 = false;
		if (obj.has("items") && obj.get("items").isJsonArray()) {
			arr = obj.getAsJsonArray("items");
			v10 = true;
		} else if (obj.has("waypoints") && obj.get("waypoints").isJsonArray()) {
			arr = obj.getAsJsonArray("waypoints");
		}
		if (arr == null) return new ReferenceCounts(0, 0);
		for (JsonElement el : arr) {
			ReferenceCounts c = v10 ? countV10ItemReference(el, preset) : countLegacyWaypointReference(el, preset);
			pristine += c.pristine();
			customized += c.customized();
		}
		for (JsonElement el : compactClumps(obj)) {
			ReferenceCounts c = countV10ItemReference(el, preset);
			pristine += c.pristine();
			customized += c.customized();
		}
		return new ReferenceCounts(pristine, customized);
	}

	/** Clumps saved in the compact form sit beside the items and carry the same label object. */
	private static JsonArray compactClumps(JsonObject root) {
		return root.has("v11Clumps") && root.get("v11Clumps").isJsonArray() ? root.getAsJsonArray("v11Clumps") : new JsonArray();
	}

	static ReferenceCounts countV10ItemReference(JsonElement el, LabelPreset preset) {
		if (el == null || !el.isJsonObject()) return new ReferenceCounts(0, 0);
		JsonObject item = el.getAsJsonObject();
		JsonObject label = item.has("label") && item.get("label").isJsonObject() ? item.getAsJsonObject("label") : null;
		if (label == null || !label.has("preset") || label.get("preset").isJsonNull()) return new ReferenceCounts(0, 0);
		if (!preset.id.equals(label.get("preset").getAsString())) return new ReferenceCounts(0, 0);
		boolean customized = label.has("customized") && label.get("customized").getAsBoolean();
		return customized ? new ReferenceCounts(0, 1) : new ReferenceCounts(1, 0);
	}

	static ReferenceCounts countLegacyWaypointReference(JsonElement el, LabelPreset preset) {
		if (el == null || !el.isJsonObject()) return new ReferenceCounts(0, 0);
		JsonObject obj = el.getAsJsonObject();
		if (!obj.has("sourcePresetId") || obj.get("sourcePresetId").isJsonNull()) return new ReferenceCounts(0, 0);
		if (!preset.id.equals(obj.get("sourcePresetId").getAsString())) return new ReferenceCounts(0, 0);
		boolean customized = obj.has("labelComposition") || obj.has("labelGlobals");
		return customized ? new ReferenceCounts(0, 1) : new ReferenceCounts(1, 0);
	}

	static void replacePresetReferencesInAllSaves(LabelPreset deletedPreset, LabelPreset replacementPreset) {
		String oldPresetId = deletedPreset != null ? deletedPreset.id : null;
		String newPresetId = replacementPreset != null ? replacementPreset.id : null;
		if (oldPresetId == null || oldPresetId.isBlank() || newPresetId == null || newPresetId.isBlank()) return;
		for (Path path : waypointSaveFiles()) {
			replacePresetReferencesInFile(path, deletedPreset, replacementPreset);
		}
	}

	static void replacePresetReferencesInFile(Path path, LabelPreset deletedPreset, LabelPreset replacementPreset) {
		try {
			JsonElement root = GSON.fromJson(Files.readString(path), JsonElement.class);
			if (!replacePresetReferences(root, deletedPreset, replacementPreset)) {
				return;
			}
			Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
			Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
			try {
				Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
			} catch (Exception ignored) {
			}
			Files.writeString(tmp, GSON.toJson(root));
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (Exception ignored) {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception ignored) {
		}
	}

	static boolean replacePresetReferences(JsonElement root, LabelPreset deletedPreset, LabelPreset replacementPreset) {
		if (root == null) return false;
		String oldPresetId = deletedPreset != null ? deletedPreset.id : null;
		String newPresetId = replacementPreset != null ? replacementPreset.id : null;
		if (oldPresetId == null || oldPresetId.isBlank()) return false;
		if (newPresetId == null || newPresetId.isBlank()) return false;
		boolean changed = false;
		if (root.isJsonArray()) {
			for (JsonElement el : root.getAsJsonArray()) {
				changed |= replaceLegacyWaypointReference(el, deletedPreset, replacementPreset);
			}
			return changed;
		}
		if (!root.isJsonObject()) return false;
		JsonObject obj = root.getAsJsonObject();
		if (obj.has("items") && obj.get("items").isJsonArray()) {
			for (JsonElement el : obj.getAsJsonArray("items")) {
				changed |= replaceV10ItemReference(el, deletedPreset, replacementPreset);
			}
		}
		for (JsonElement el : compactClumps(obj)) {
			changed |= replaceV10ItemReference(el, deletedPreset, replacementPreset);
		}
		if (obj.has("waypoints") && obj.get("waypoints").isJsonArray()) {
			for (JsonElement el : obj.getAsJsonArray("waypoints")) {
				changed |= replaceLegacyWaypointReference(el, deletedPreset, replacementPreset);
			}
		}
		return changed;
	}

	static boolean replaceV10ItemReference(JsonElement el, LabelPreset deletedPreset, LabelPreset replacementPreset) {
		if (el == null || !el.isJsonObject()) return false;
		String oldPresetId = deletedPreset != null ? deletedPreset.id : null;
		String newPresetId = replacementPreset != null ? replacementPreset.id : null;
		JsonObject item = el.getAsJsonObject();
		JsonObject label = item.has("label") && item.get("label").isJsonObject() ? item.getAsJsonObject("label") : null;
		if (label == null || !label.has("preset") || label.get("preset").isJsonNull()) return false;
		if (!oldPresetId.equals(label.get("preset").getAsString())) return false;
		IconElement remapIcon = effectiveV10RemapIcon(label, deletedPreset);
		label.addProperty("preset", newPresetId);
		clearStaleV10LabelCustomizations(label, deletedPreset);
		preserveV10RemappedIconSource(label, replacementPreset, remapIcon);
		return true;
	}

	static boolean replaceLegacyWaypointReference(JsonElement el, LabelPreset deletedPreset, LabelPreset replacementPreset) {
		if (el == null || !el.isJsonObject()) return false;
		String oldPresetId = deletedPreset != null ? deletedPreset.id : null;
		String newPresetId = replacementPreset != null ? replacementPreset.id : null;
		JsonObject obj = el.getAsJsonObject();
		if (!obj.has("sourcePresetId") || obj.get("sourcePresetId").isJsonNull()) return false;
		if (!oldPresetId.equals(obj.get("sourcePresetId").getAsString())) return false;
		IconElement remapIcon = effectiveLegacyRemapIcon(obj, deletedPreset);
		obj.addProperty("sourcePresetId", newPresetId);
		clearStaleLegacyWaypointCustomizations(obj, deletedPreset);
		preserveLegacyRemappedIconSource(obj, replacementPreset, remapIcon);
		return true;
	}

	static IconElement effectiveV10RemapIcon(JsonObject label, LabelPreset deletedPreset) {
		if (label != null) {
			JsonObject custom = label.has("customizations") && label.get("customizations").isJsonObject() ? label.getAsJsonObject("customizations") : null;
			if (custom != null && custom.has("composition") && custom.get("composition").isJsonObject()) {
				LabelComposition comp = fromJsonElement(custom.get("composition"), LabelComposition.class);
				comp = comp != null ? LabelCompositions.migrate(comp) : null;
				if (comp != null && comp.icon != null) {
					return comp.icon;
				}
			}
		}
		return deletedPreset != null && deletedPreset.composition != null ? deletedPreset.composition.icon : null;
	}

	static IconElement effectiveLegacyRemapIcon(JsonObject obj, LabelPreset deletedPreset) {
		if (obj != null && obj.has("labelComposition") && obj.get("labelComposition").isJsonObject()) {
			LabelComposition comp = fromJsonElement(obj.get("labelComposition"), LabelComposition.class);
			comp = comp != null ? LabelCompositions.migrate(comp) : null;
			if (comp != null && comp.icon != null) {
				return comp.icon;
			}
		}
		return deletedPreset != null && deletedPreset.composition != null ? deletedPreset.composition.icon : null;
	}

	static void preserveV10RemappedIconSource(JsonObject label, LabelPreset replacementPreset, IconElement sourceIcon) {
		// A layout the player made survives the stale check and already holds their icon.
		if (label != null && label.has("customizations") && label.get("customizations").isJsonObject()
			&& hasReadableComposition(label.getAsJsonObject("customizations"), "composition")) return;
		LabelComposition custom = remappedCompositionWithPreservedIcon(replacementPreset, sourceIcon);
		if (label == null || custom == null) return;
		JsonObject customizations = label.has("customizations") && label.get("customizations").isJsonObject()
			? label.getAsJsonObject("customizations")
			: new JsonObject();
		customizations.add("composition", GSON.toJsonTree(custom));
		label.add("customizations", customizations);
		label.addProperty("customized", true);
	}

	private static boolean hasReadableComposition(JsonObject owner, String key) {
		return owner.has(key) && owner.get(key).isJsonObject() && fromJsonElement(owner.get(key), LabelComposition.class) != null;
	}

	static void preserveLegacyRemappedIconSource(JsonObject obj, LabelPreset replacementPreset, IconElement sourceIcon) {
		if (obj != null && hasReadableComposition(obj, "labelComposition")) return;
		LabelComposition custom = remappedCompositionWithPreservedIcon(replacementPreset, sourceIcon);
		if (obj == null || custom == null) return;
		obj.add("labelComposition", GSON.toJsonTree(custom));
		obj.addProperty("labelType", Waypoint.LabelType.STYLIST.name());
	}

	static LabelComposition remappedCompositionWithPreservedIcon(LabelPreset replacementPreset, IconElement sourceIcon) {
		if (replacementPreset == null || replacementPreset.composition == null || replacementPreset.composition.icon == null || sourceIcon == null) {
			return null;
		}
		LabelComposition custom = LabelCompositions.deepCopy(replacementPreset.composition);
		if (custom == null || custom.icon == null) {
			return null;
		}
		copyIconSourceAndSubsource(sourceIcon, custom.icon);
		return LabelCompositions.equals(custom, replacementPreset.composition) ? null : custom;
	}

	static void clearStaleV10LabelCustomizations(JsonObject label, LabelPreset deletedPreset) {
		if (label == null || deletedPreset == null) return;
		JsonObject custom = label.has("customizations") && label.get("customizations").isJsonObject() ? label.getAsJsonObject("customizations") : null;
		if (custom == null) return;
		if (custom.has("composition") && custom.get("composition").isJsonObject()) {
			LabelComposition comp = fromJsonElement(custom.get("composition"), LabelComposition.class);
			if (comp != null && compositionMatchesDeletedPresetForRemap(LabelCompositions.migrate(comp), deletedPreset)) {
				custom.remove("composition");
			}
		}
		if (custom.has("globals") && custom.get("globals").isJsonObject()) {
			LabelGlobals globals = fromJsonElement(custom.get("globals"), LabelGlobals.class);
			if (globals != null && LabelGlobals.equals(globals, deletedPreset.globals)) {
				custom.remove("globals");
			}
		}
		if (custom.size() == 0) {
			label.addProperty("customized", false);
			label.add("customizations", JsonNull.INSTANCE);
		}
	}

	static void clearStaleLegacyWaypointCustomizations(JsonObject obj, LabelPreset deletedPreset) {
		if (obj == null || deletedPreset == null) return;
		if (obj.has("labelComposition") && obj.get("labelComposition").isJsonObject()) {
			LabelComposition comp = fromJsonElement(obj.get("labelComposition"), LabelComposition.class);
			if (comp != null && compositionMatchesDeletedPresetForRemap(LabelCompositions.migrate(comp), deletedPreset)) {
				obj.remove("labelComposition");
			}
		}
		if (obj.has("labelGlobals") && obj.get("labelGlobals").isJsonObject()) {
			LabelGlobals globals = fromJsonElement(obj.get("labelGlobals"), LabelGlobals.class);
			if (globals != null && LabelGlobals.equals(globals, deletedPreset.globals)) {
				obj.remove("labelGlobals");
			}
		}
	}

	static <T> T fromJsonElement(JsonElement element, Class<T> type) {
		try {
			return GSON.fromJson(element, type);
		} catch (Exception ignored) {
			return null;
		}
	}
}
