package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WwPaths;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class PresetLibraryScreen extends Screen {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int BASE_PANEL_W = 720;
	private static final int BASE_PANEL_H = 420;
	private static final int PAD = 12;
	private static final int HEADER_H = 24;
	private static final int TAB_H = 20;
	private static final int ROW_H = 22;
	private static final int BUTTON_H = 18;
	private static final int SEARCH_H = 18;
	private static final Identifier EYE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/eye_icon.png");
	private static final Identifier EYE_CLOSED_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/eye_closed_icon.png");

	private enum Tab {
		MY_PRESETS,
		DISCOVER
	}

	private final Screen parent;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int tabX;
	private int tabY;
	private int tabW;
	private int tabH;
	private int listX;
	private int listY;
	private int listW;
	private int listH;
	private Tab activeTab = Tab.MY_PRESETS;
	private final PillIndicator tabIndicator = new PillIndicator();
	private long lastPillTickMs;
	private float screenScale = 1.0f;
	private EditBox searchBox;
	private EditBox renameBox;
	private String editingPresetId;
	private String draggingPresetId;
	private int dragStartIndex = -1;
	private int dragTargetIndex = -1;
	private double dragStartY;
	private double dragCurrentY;
	private boolean dragMoved;
	private boolean focusSearchAfterInit;
	private String discoverSearch = "";
	private List<BuiltInPresets.Definition> discoverRows = List.of();
	private List<LabelPreset> myRows = List.of();

	public PresetLibraryScreen(Screen parent) {
		super(Component.literal("Presets"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		renameBox = null;
		LabelPresetStore.ensureLoaded();

		Minecraft mc = Minecraft.getInstance();
		WwConfig cfg = wWaypointsClient.getConfig();
		screenScale = WwUiScale.menuScaleFactor(mc, cfg);
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		panelW = Math.min(BASE_PANEL_W, Math.max(560, this.width - 56));
		panelH = Math.min(BASE_PANEL_H, Math.max(320, this.height - 56));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
		tabX = panelX + PAD;
		tabY = panelY + HEADER_H + PAD;
		tabW = panelW - PAD * 2;
		tabH = TAB_H;
		listX = panelX + PAD;
		listY = tabY + tabH + 6 + (activeTab == Tab.DISCOVER ? SEARCH_H + 5 : 0);
		listW = panelW - PAD * 2;
		listH = panelH - HEADER_H - PAD * 3 - tabH - BUTTON_H - 8;
		if (activeTab == Tab.DISCOVER) {
			listH -= SEARCH_H + 5;
			searchBox = new OffsetEditBox(this.font, listX + 6, tabY + tabH + 5, Math.max(1, listW - 12), SEARCH_H, Component.literal("Search built-in presets"), 3);
			searchBox.setHint(Component.literal("Search built-in presets..."));
			searchBox.setMaxLength(80);
			searchBox.setValue(discoverSearch);
			searchBox.setBordered(false);
			searchBox.setResponder(v -> {
				discoverSearch = v != null ? v : "";
				rebuildRows();
				focusSearchAfterInit = true;
				this.init();
			});
			addRenderableWidget(searchBox);
			if (focusSearchAfterInit) {
				searchBox.setFocused(true);
				searchBox.setCursorPosition(searchBox.getValue().length());
				searchBox.setHighlightPos(searchBox.getCursorPosition());
				this.setInitialFocus(searchBox);
				focusSearchAfterInit = false;
			}
		} else {
			searchBox = null;
		}
		rebuildRows();

		int y = listY + 1;
		int actionW = 72;
		int editW = 54;
		int deleteW = 64;
		int visibilityW = 20;
		int actionX = listX + listW - actionW - 8;
		int deleteX = listX + listW - deleteW - 8;
		int editX = deleteX - editW - 6;
		int visibilityX = editX - visibilityW - 8;

		if (activeTab == Tab.MY_PRESETS) {
			int totalPresets = myRows.size();
			int visiblePresetCount = visiblePresetCount(myRows);
			for (LabelPreset preset : myRows) {
				if (y + ROW_H > listY + listH) break;
				LabelPreset captured = preset;
				if (preset != null && preset.id != null && preset.id.equals(editingPresetId)) {
					int renameW = Math.max(40, visibilityX - listX - 12);
					renameBox = new OffsetEditBox(this.font, listX + 7, y + 3, renameW, 16, Component.literal("Preset name"), 2);
					renameBox.setMaxLength(64);
					renameBox.setBordered(false);
					renameBox.setValue(preset.name != null ? preset.name : "");
					renameBox.setCursorPosition(renameBox.getValue().length());
					renameBox.setHighlightPos(renameBox.getCursorPosition());
					addRenderableWidget(renameBox);
					this.setFocused(renameBox);
					renameBox.setFocused(true);
				}
				GlassyButton edit = new GlassyButton(
					editX, y + 3, editW, 16,
					Component.literal("Edit"),
					() -> {
						commitInlineRename();
						if (captured != null && captured.id != null && parent instanceof PresetLibraryParent refreshable) {
							refreshable.openPresetForEditing(captured.id);
						}
					}
				);
				addRenderableWidget(edit);
				GlassyButton del = new GlassyButton(
					deleteX, y + 3, deleteW, 16,
					Component.literal("Delete"),
					() -> openDeleteConfirmation(captured),
					false,
					GlassyButton.Style.DANGER
				);
				del.active = totalPresets > 1;
				addRenderableWidget(del);
				GlassyTextureButton visible = new GlassyTextureButton(
					visibilityX, y + 3, visibilityW, 16,
					Component.literal(captured != null && captured.visibleInLists ? "Hide preset" : "Show preset"),
					() -> captured != null && captured.visibleInLists ? EYE_ICON : EYE_CLOSED_ICON,
					14,
					1,
					() -> {
						if (captured != null && captured.id != null) {
							boolean visibleInLists = !captured.visibleInLists;
							if (LabelPresetStore.setVisibleInLists(captured.id, visibleInLists)) {
								captured.visibleInLists = visibleInLists;
							}
						}
					}
				);
				visible.active = !(captured != null && captured.visibleInLists && visiblePresetCount <= 1);
				addRenderableWidget(visible);
				y += ROW_H;
			}
		} else {
			for (BuiltInPresets.Definition def : discoverRows) {
				if (y + ROW_H > listY + listH) break;
				BuiltInPresets.Definition captured = def;
				GlassyButton use = new GlassyButton(
					actionX, y + 3, actionW, 16,
					Component.literal("Use"),
					() -> {
						LabelPresetStore.useBuiltIn(captured.builtInId());
						activeTab = Tab.MY_PRESETS;
						this.init();
					}
				);
				addRenderableWidget(use);
				y += ROW_H;
			}
		}

		int doneW = 80;
		addRenderableWidget(new GlassyButton(panelX + panelW - PAD - doneW, panelY + panelH - PAD - BUTTON_H, doneW, BUTTON_H, Component.literal("Done"), () -> {
			commitInlineRename();
			if (parent instanceof PresetLibraryParent refreshable) {
				refreshable.onPresetLibraryClosed();
			}
			if (this.minecraft != null) this.minecraft.setScreen(parent);
		}, true));
	}

	public interface PresetLibraryParent {
		void onPresetLibraryClosed();

		default void openPresetForEditing(String presetId) {
			onPresetLibraryClosed();
		}
	}

	private void rebuildRows() {
		myRows = LabelPresetStore.myPresets();
		String q = discoverSearch != null ? discoverSearch.trim().toLowerCase(Locale.ROOT) : "";
		ArrayList<BuiltInPresets.Definition> out = new ArrayList<>();
		for (BuiltInPresets.Definition def : BuiltInPresets.all()) {
			if (q.isEmpty() || def.displayName().toLowerCase(Locale.ROOT).contains(q)) {
				out.add(def);
			}
		}
		discoverRows = out;
	}

	private void openDeleteConfirmation(LabelPreset preset) {
		if (preset == null || this.minecraft == null) return;
		List<LabelPreset> replacements = replacementPresetsFor(preset);
		if (replacements.isEmpty()) {
			return;
		}
		PresetDeleteConfirmScreen.AffectCounts counts = countAffectedWaypoints(preset);
		if (counts.total() <= 0) {
			applyDeletion(preset, null);
			if (this.minecraft != null) this.minecraft.setScreen(this);
			this.init();
			return;
		}
		this.minecraft.setScreen(new PresetDeleteConfirmScreen(
			this,
			preset,
			counts,
			replacements,
			replacement -> {
				applyDeletion(preset, replacement);
				if (this.minecraft != null) this.minecraft.setScreen(this);
				this.init();
			},
			() -> {
				if (this.minecraft != null) this.minecraft.setScreen(this);
				this.init();
			}
		));
	}

	private List<LabelPreset> replacementPresetsFor(LabelPreset preset) {
		ArrayList<LabelPreset> out = new ArrayList<>();
		for (LabelPreset p : LabelPresetStore.myPresets()) {
			if (p == null || p.id == null) continue;
			if (preset != null && p.id.equals(preset.id)) continue;
			out.add(p);
		}
		return out;
	}

	private static int visiblePresetCount(List<LabelPreset> presets) {
		int count = 0;
		if (presets == null) return 0;
		for (LabelPreset p : presets) {
			if (p != null && p.visibleInLists) count++;
		}
		return count;
	}

	private void applyDeletion(LabelPreset preset, LabelPreset replacement) {
		if (preset == null || preset.id == null) return;
		String replacementId = replacement != null ? replacement.id : "";
		try {
			if (wWaypointsClient.waypointManager != null) {
				boolean changedLiveWaypoints = false;
				for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
					if (wp == null || !preset.id.equals(wp.getSourcePresetId())) continue;
					if (replacementId != null && !replacementId.isBlank()) {
						wp.setSourcePresetId(replacementId);
						changedLiveWaypoints = true;
					} else {
						boolean customizedComposition = wp.hasLabelComposition() && !LabelCompositions.equals(wp.getLabelComposition(), preset.composition);
						boolean customizedGlobals = wp.hasLabelGlobals() && !LabelGlobals.equals(wp.getLabelGlobals(), preset.globals);
						wp.clearSourcePresetId();
						changedLiveWaypoints = true;
						if (!customizedComposition && !customizedGlobals) {
							wp.clearLabelComposition();
							wp.clearLabelGlobals();
						}
					}
				}
				if (changedLiveWaypoints) {
					wWaypointsClient.saveWaypoints();
				}
			}
		} catch (Throwable ignored) {
		}
		if (replacementId != null && !replacementId.isBlank()) {
			replacePresetReferencesInAllSaves(preset.id, replacementId);
		}
		var cfg = wWaypointsClient.getConfig();
		if (cfg != null) {
			boolean configChanged = false;
			String newConfigPresetId = replacementId != null ? replacementId : "";
			if (preset.id.equals(cfg.activeLabelPresetId)) {
				cfg.activeLabelPresetId = newConfigPresetId;
				configChanged = true;
			}
			configChanged |= replaceDefaultPresetId(cfg.singleWaypointDefaults, preset.id, newConfigPresetId);
			configChanged |= replaceDefaultPresetId(cfg.clumpDefaults, preset.id, newConfigPresetId);
			configChanged |= replaceDefaultPresetId(cfg.groupDefaults, preset.id, newConfigPresetId);
			if (configChanged) {
				wWaypointsClient.saveConfig();
			}
		}
		if (!LabelPresetStore.deletePreset(preset.id)) {
			wWaypointsClient.toast("At least one label preset must exist.");
		}
	}

	private static boolean replaceDefaultPresetId(WwConfig.TypeDefaults defaults, String oldPresetId, String newPresetId) {
		if (defaults == null || oldPresetId == null || !oldPresetId.equals(defaults.defaultLabelPresetId)) {
			return false;
		}
		defaults.defaultLabelPresetId = newPresetId != null ? newPresetId : "";
		return true;
	}

	private PresetDeleteConfirmScreen.AffectCounts countAffectedWaypoints(LabelPreset preset) {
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

	private record ReferenceCounts(int pristine, int customized) {
		int total() {
			return pristine + customized;
		}
	}

	private static ReferenceCounts countLivePresetReferences(LabelPreset preset) {
		if (preset == null || preset.id == null || wWaypointsClient.waypointManager == null) {
			return new ReferenceCounts(0, 0);
		}
		int pristine = 0;
		int customized = 0;
		try {
			for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
				if (wp == null || !preset.id.equals(wp.getSourcePresetId())) continue;
				boolean customizedComposition = wp.hasLabelComposition() && !LabelCompositions.equals(wp.getLabelComposition(), preset.composition);
				boolean customizedGlobals = wp.hasLabelGlobals() && !LabelGlobals.equals(wp.getLabelGlobals(), preset.globals);
				if (customizedComposition || customizedGlobals) customized++;
				else pristine++;
			}
		} catch (Throwable ignored) {
		}
		return new ReferenceCounts(pristine, customized);
	}

	private static List<Path> waypointSaveFiles() {
		ArrayList<Path> out = new ArrayList<>();
		Set<Path> seen = new HashSet<>();
		for (Path root : List.of(WwPaths.worldsRootDir(), WwPaths.worldsDir(), WwPaths.baseDir())) {
			if (!Files.isDirectory(root)) continue;
			try (var stream = Files.walk(root)) {
				stream
					.filter(Files::isRegularFile)
					.filter(PresetLibraryScreen::isWaypointJsonFile)
					.forEach(path -> {
						Path normalized = path.toAbsolutePath().normalize();
						if (seen.add(normalized)) out.add(normalized);
					});
			} catch (Exception ignored) {
			}
		}
		return out;
	}

	private static Path activeWaypointSavePath() {
		try {
			String worldId = wWaypointsClient.getCurrentWorldId();
			String dimensionId = wWaypointsClient.getActiveDimensionId();
			if (worldId == null || worldId.isBlank()) {
				return null;
			}
			return WaypointStorage.getPathForDimensionId(worldId, dimensionId).toAbsolutePath().normalize();
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static boolean samePath(Path a, Path b) {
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

	private static boolean isCurrentWorldSaveFile(Path path) {
		if (path == null) {
			return false;
		}
		Path normalized = path.toAbsolutePath().normalize();
		WaypointStorage.WorldLocation location = WaypointStorage.getActiveLocation();
		if (location != null) {
			Path currentRoot = WwPaths.worldDir(location.kind(), location.safeName()).toAbsolutePath().normalize();
			if (normalized.startsWith(currentRoot)) {
				return true;
			}
		}
		String worldId = wWaypointsClient.getCurrentWorldId();
		if (worldId == null || worldId.isBlank()) {
			return false;
		}
		Path legacyWorldsRoot = WwPaths.worldsDir().resolve(worldId).toAbsolutePath().normalize();
		if (normalized.startsWith(legacyWorldsRoot)) {
			return true;
		}
		Path legacyPerWorldRoot = WwPaths.baseDir().resolve(worldId).toAbsolutePath().normalize();
		if (normalized.startsWith(legacyPerWorldRoot)) {
			return true;
		}
		Path legacyFlatFile = WwPaths.baseDir().resolve(worldId + ".json").toAbsolutePath().normalize();
		return normalized.equals(legacyFlatFile);
	}

	private static boolean isWaypointJsonFile(Path path) {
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

	private static ReferenceCounts countPresetReferencesInFile(Path path, LabelPreset preset) {
		try {
			JsonElement root = GSON.fromJson(Files.readString(path), JsonElement.class);
			return countPresetReferences(root, preset);
		} catch (Exception ignored) {
			return new ReferenceCounts(0, 0);
		}
	}

	private static ReferenceCounts countPresetReferences(JsonElement root, LabelPreset preset) {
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
		return new ReferenceCounts(pristine, customized);
	}

	private static ReferenceCounts countV10ItemReference(JsonElement el, LabelPreset preset) {
		if (el == null || !el.isJsonObject()) return new ReferenceCounts(0, 0);
		JsonObject item = el.getAsJsonObject();
		JsonObject label = item.has("label") && item.get("label").isJsonObject() ? item.getAsJsonObject("label") : null;
		if (label == null || !label.has("preset") || label.get("preset").isJsonNull()) return new ReferenceCounts(0, 0);
		if (!preset.id.equals(label.get("preset").getAsString())) return new ReferenceCounts(0, 0);
		boolean customized = label.has("customized") && label.get("customized").getAsBoolean();
		return customized ? new ReferenceCounts(0, 1) : new ReferenceCounts(1, 0);
	}

	private static ReferenceCounts countLegacyWaypointReference(JsonElement el, LabelPreset preset) {
		if (el == null || !el.isJsonObject()) return new ReferenceCounts(0, 0);
		JsonObject obj = el.getAsJsonObject();
		if (!obj.has("sourcePresetId") || obj.get("sourcePresetId").isJsonNull()) return new ReferenceCounts(0, 0);
		if (!preset.id.equals(obj.get("sourcePresetId").getAsString())) return new ReferenceCounts(0, 0);
		boolean customized = obj.has("labelComposition") || obj.has("labelGlobals");
		return customized ? new ReferenceCounts(0, 1) : new ReferenceCounts(1, 0);
	}

	private static void replacePresetReferencesInAllSaves(String oldPresetId, String newPresetId) {
		if (oldPresetId == null || oldPresetId.isBlank() || newPresetId == null || newPresetId.isBlank()) return;
		for (Path path : waypointSaveFiles()) {
			replacePresetReferencesInFile(path, oldPresetId, newPresetId);
		}
	}

	private static void replacePresetReferencesInFile(Path path, String oldPresetId, String newPresetId) {
		try {
			JsonElement root = GSON.fromJson(Files.readString(path), JsonElement.class);
			if (!replacePresetReferences(root, oldPresetId, newPresetId)) {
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

	private static boolean replacePresetReferences(JsonElement root, String oldPresetId, String newPresetId) {
		if (root == null) return false;
		boolean changed = false;
		if (root.isJsonArray()) {
			for (JsonElement el : root.getAsJsonArray()) {
				changed |= replaceLegacyWaypointReference(el, oldPresetId, newPresetId);
			}
			return changed;
		}
		if (!root.isJsonObject()) return false;
		JsonObject obj = root.getAsJsonObject();
		if (obj.has("items") && obj.get("items").isJsonArray()) {
			for (JsonElement el : obj.getAsJsonArray("items")) {
				changed |= replaceV10ItemReference(el, oldPresetId, newPresetId);
			}
		}
		if (obj.has("waypoints") && obj.get("waypoints").isJsonArray()) {
			for (JsonElement el : obj.getAsJsonArray("waypoints")) {
				changed |= replaceLegacyWaypointReference(el, oldPresetId, newPresetId);
			}
		}
		return changed;
	}

	private static boolean replaceV10ItemReference(JsonElement el, String oldPresetId, String newPresetId) {
		if (el == null || !el.isJsonObject()) return false;
		JsonObject item = el.getAsJsonObject();
		JsonObject label = item.has("label") && item.get("label").isJsonObject() ? item.getAsJsonObject("label") : null;
		if (label == null || !label.has("preset") || label.get("preset").isJsonNull()) return false;
		if (!oldPresetId.equals(label.get("preset").getAsString())) return false;
		label.addProperty("preset", newPresetId);
		return true;
	}

	private static boolean replaceLegacyWaypointReference(JsonElement el, String oldPresetId, String newPresetId) {
		if (el == null || !el.isJsonObject()) return false;
		JsonObject obj = el.getAsJsonObject();
		if (!obj.has("sourcePresetId") || obj.get("sourcePresetId").isJsonNull()) return false;
		if (!oldPresetId.equals(obj.get("sourcePresetId").getAsString())) return false;
		obj.addProperty("sourcePresetId", newPresetId);
		return true;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		int mx = (int)Math.round(mouseX / screenScale);
		int my = (int)Math.round(mouseY / screenScale);
		g.pose().pushMatrix();
		g.pose().scale(screenScale, screenScale);
		g.fill(0, 0, this.width, this.height, GlassyTheme.OVERLAY_DIM);
		g.fill(panelX - 8, panelY - 8, panelX + panelW + 8, panelY + panelH + 8, 0xE80B0D10);
		g.renderOutline(panelX - 8, panelY - 8, panelW + 16, panelH + 16, 0x80606A75);
		g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0x70101010);
		g.renderOutline(panelX, panelY, panelW, panelH, GlassyTheme.PANEL_BORDER);
		g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, GlassyTheme.PANEL_HEADER_BG);
		g.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 5, GlassyTheme.TEXT);
		renderTabs(g, mx, my);
		if (activeTab == Tab.DISCOVER) {
			boolean searchHovered = mx >= listX && mx <= listX + listW && my >= tabY + tabH + 5 && my <= tabY + tabH + 5 + SEARCH_H;
			boolean searchFocused = searchBox != null && searchBox.isFocused();
			g.fill(listX, tabY + tabH + 5, listX + listW, tabY + tabH + 5 + SEARCH_H, 0x40181818);
			g.renderOutline(listX, tabY + tabH + 5, listW, SEARCH_H, searchFocused ? GlassyTheme.ACCENT_DIM : (searchHovered ? GlassyTheme.CONTROL_BORDER_HOVER : GlassyTheme.PANEL_BORDER));
		}
		g.fill(listX, listY, listX + listW, listY + listH, 0x48101010);
		g.renderOutline(listX, listY, listW, listH, 0x664F5964);
		int x = listX + 7;
		int y = listY + 1;
		int editW = 54;
		int deleteW = 64;
		int visibilityW = 20;
		int nameW = Math.max(40, listW - editW - deleteW - visibilityW - 68);
		if (activeTab == Tab.MY_PRESETS) {
			List<LabelPreset> presets = myRows;
			if (presets.isEmpty()) {
				g.drawCenteredString(this.font, Component.literal("No presets saved"), listX + listW / 2, listY + listH / 2 - 4, GlassyTheme.TEXT_SUBTLE);
			}
			for (LabelPreset preset : presets) {
				if (y + ROW_H > listY + listH) break;
				boolean hovered = mx >= listX && mx <= listX + listW && my >= y && my <= y + ROW_H;
				boolean dragging = preset != null && preset.id != null && preset.id.equals(draggingPresetId) && dragMoved;
				int bg = hovered ? GlassyTheme.ROW_HOVER_BG : 0;
				if (bg != 0) {
					g.fill(listX + 1, y, listX + listW - 1, y + ROW_H, bg);
				}
				if (preset != null && !preset.visibleInLists) {
					g.fill(listX + 1, y, listX + listW - 1, y + ROW_H, 0x22000000);
				}
				if (!dragging && (preset == null || preset.id == null || !preset.id.equals(editingPresetId))) {
					String label = LabelPresetStore.displayNameWithState(preset);
					if (this.font.width(label) > nameW) {
						label = this.font.plainSubstrByWidth(label, nameW - this.font.width("...")) + "...";
					}
					g.drawString(this.font, Component.literal(label), x, y + 7, preset != null && preset.visibleInLists ? GlassyTheme.TEXT : GlassyTheme.TEXT_SUBTLE, false);
				}
				y += ROW_H;
			}
			renderDragPreview(g, mx, my, nameW);
		} else {
			for (BuiltInPresets.Definition def : discoverRows) {
				if (y + ROW_H > listY + listH) break;
				boolean hovered = mx >= listX && mx <= listX + listW && my >= y && my <= y + ROW_H;
				int bg = hovered ? GlassyTheme.ROW_HOVER_BG : 0;
				if (bg != 0) {
					g.fill(listX + 1, y, listX + listW - 1, y + ROW_H, bg);
				}
				g.drawString(this.font, Component.literal(def.displayName()), x, y + 7, GlassyTheme.TEXT, false);
				y += ROW_H;
			}
		}

		super.render(g, mx, my, delta);
		g.pose().popMatrix();
	}

	private void renderDragPreview(GuiGraphics g, int mouseX, int mouseY, int nameW) {
		if (draggingPresetId == null || !dragMoved) return;
		int targetY = listY + 1 + Math.max(0, dragTargetIndex) * ROW_H;
		g.fill(listX + 3, targetY - 1, listX + listW - 3, targetY + 1, GlassyTheme.ACCENT);
		LabelPreset dragging = null;
		for (LabelPreset preset : myRows) {
			if (preset != null && draggingPresetId.equals(preset.id)) {
				dragging = preset;
				break;
			}
		}
		if (dragging == null) return;
		int y = (int)Math.round(dragCurrentY - ROW_H / 2.0);
		y = Math.max(listY + 1, Math.min(listY + listH - ROW_H, y));
		g.fill(listX + 1, y, listX + listW - 1, y + ROW_H, GlassyTheme.ROW_SELECTED_BG);
		g.fill(listX + 1, y, listX + 3, y + ROW_H, GlassyTheme.ROW_SELECTED_STRIP);
		String label = LabelPresetStore.displayNameWithState(dragging);
		if (this.font.width(label) > nameW) {
			label = this.font.plainSubstrByWidth(label, nameW - this.font.width("...")) + "...";
		}
		g.drawString(this.font, Component.literal(label), listX + 7, y + 7, GlassyTheme.TEXT, false);
	}

	private void renderTabs(GuiGraphics g, int mouseX, int mouseY) {
		tickPillIndicator();
		fillRounded(g, tabX, tabY, tabX + tabW, tabY + tabH, 1342703624);
		outlineRounded(g, tabX, tabY, tabX + tabW, tabY + tabH, 822083583);
		int half = tabW / 2;
		int pillPad = 3;
		int activeIdx = activeTab == Tab.MY_PRESETS ? 0 : 1;
		int activeX0 = activeIdx == 0 ? tabX + pillPad : tabX + half + pillPad;
		int activeX1 = activeIdx == 0 ? tabX + half - pillPad : tabX + tabW - pillPad;
		tabIndicator.setTarget(activeX0, tabY + pillPad, activeX1, tabY + tabH - pillPad);
		if (tabIndicator.initialized) {
			fillRounded(g, Math.round(tabIndicator.x0), Math.round(tabIndicator.y0), Math.round(tabIndicator.x1), Math.round(tabIndicator.y1), -14009771);
			outlineRounded(g, Math.round(tabIndicator.x0), Math.round(tabIndicator.y0), Math.round(tabIndicator.x1), Math.round(tabIndicator.y1), -11756801);
		}
		renderTabLabel(g, "My Presets", 0, mouseX, mouseY, half, pillPad);
		renderTabLabel(g, "Built-in Presets", 1, mouseX, mouseY, half, pillPad);
	}

	private void renderTabLabel(GuiGraphics g, String label, int idx, int mouseX, int mouseY, int half, int pillPad) {
		int x0 = idx == 0 ? tabX : tabX + half;
		int x1 = idx == 0 ? tabX + half : tabX + tabW;
		int px0 = x0 + pillPad;
		int px1 = x1 - pillPad;
		int py0 = tabY + pillPad;
		int py1 = tabY + tabH - pillPad;
		float overlap = tabIndicator.initialized ? pillOverlapT(px0, py0, px1, py1, tabIndicator.x0, tabIndicator.y0, tabIndicator.x1, tabIndicator.y1) : 0.0F;
		boolean hovered = mouseX >= x0 && mouseX <= x1 && mouseY >= tabY && mouseY <= tabY + tabH;
		if (hovered && overlap < 0.1F) {
			fillRounded(g, px0, py0, px1, py1, 536870911);
		}
		int color = argbLerp(-4208688, -1381654, overlap);
		int textW = this.font.width(label);
		g.drawString(this.font, Component.literal(label), x0 + (x1 - x0 - textW) / 2, tabY + (tabH - 8) / 2, color, false);
	}

	private void tickPillIndicator() {
		long now = System.currentTimeMillis();
		long dt = lastPillTickMs == 0L ? 0L : now - lastPillTickMs;
		lastPillTickMs = now;
		tabIndicator.tick(dt);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (scaled.button() == 0 && renameBox != null && editingPresetId != null
			&& (scaled.x() < renameBox.getX() || scaled.x() > renameBox.getX() + renameBox.getWidth()
			|| scaled.y() < renameBox.getY() || scaled.y() > renameBox.getY() + renameBox.getHeight())) {
			commitInlineRename();
		}
		if (scaled.button() == 0 && scaled.x() >= tabX && scaled.x() <= tabX + tabW && scaled.y() >= tabY && scaled.y() <= tabY + tabH) {
			Tab next = scaled.x() < tabX + tabW / 2 ? Tab.MY_PRESETS : Tab.DISCOVER;
			if (next != activeTab) {
				commitInlineRename();
				activeTab = next;
				this.init();
			}
			return true;
		}
		int rowNameRight = listX + listW - 154;
		if (scaled.button() == 0 && doubleClick && activeTab == Tab.MY_PRESETS && scaled.x() >= listX && scaled.x() < rowNameRight && scaled.y() >= listY && scaled.y() <= listY + listH) {
			int idx = (int)((scaled.y() - listY - 1) / ROW_H);
			if (idx >= 0 && idx < myRows.size()) {
				beginInlineRename(myRows.get(idx));
				return true;
			}
		}
		if (scaled.button() == 0 && !doubleClick && activeTab == Tab.MY_PRESETS && scaled.x() >= listX && scaled.x() < rowNameRight && scaled.y() >= listY && scaled.y() <= listY + listH) {
			int idx = (int)((scaled.y() - listY - 1) / ROW_H);
			if (idx >= 0 && idx < myRows.size()) {
				LabelPreset p = myRows.get(idx);
				draggingPresetId = p != null ? p.id : null;
				dragStartIndex = idx;
				dragTargetIndex = idx;
				dragStartY = scaled.y();
				dragCurrentY = scaled.y();
				dragMoved = false;
			}
		}
		return super.mouseClicked(scaled, doubleClick);
	}

	private void beginInlineRename(LabelPreset preset) {
		if (preset == null || preset.id == null) return;
		draggingPresetId = null;
		editingPresetId = preset.id;
		this.init();
	}

	private void commitInlineRename() {
		if (editingPresetId == null || renameBox == null) {
			editingPresetId = null;
			renameBox = null;
			return;
		}
		String value = renameBox.getValue() != null ? renameBox.getValue().trim() : "";
		String id = editingPresetId;
		editingPresetId = null;
		renameBox = null;
		if (!value.isEmpty()) {
			LabelPresetStore.renamePreset(id, value);
		}
		this.init();
	}

	private void cancelInlineRename() {
		editingPresetId = null;
		renameBox = null;
		this.init();
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (scaled.button() == 0 && draggingPresetId != null) {
			if (dragMoved && dragTargetIndex >= 0) {
				LabelPresetStore.movePreset(draggingPresetId, dragTargetIndex);
			}
			draggingPresetId = null;
			dragStartIndex = -1;
			dragTargetIndex = -1;
			dragMoved = false;
			this.init();
			return true;
		}
		return super.mouseReleased(scaled);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (scaled.button() == 0 && draggingPresetId != null) {
			dragCurrentY = scaled.y();
			if (Math.abs(dragCurrentY - dragStartY) > 3.0) {
				dragMoved = true;
			}
			int idx = (int)Math.floor((dragCurrentY - listY - 1 + ROW_H / 2.0) / ROW_H);
			dragTargetIndex = Math.max(0, Math.min(Math.max(0, myRows.size() - 1), idx));
			return true;
		}
		return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && editingPresetId != null) {
			if (event.key() == 257 || event.key() == 335) {
				commitInlineRename();
				return true;
			}
			if (event.key() == 256) {
				cancelInlineRename();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	private static void fillRounded(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
		if (x1 <= x0 || y1 <= y0) return;
		g.fill(x0 + 1, y0, x1 - 1, y1, color);
		g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
		g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
	}

	private static void outlineRounded(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
		if (x1 <= x0 + 1 || y1 <= y0 + 1) return;
		g.fill(x0 + 1, y0, x1 - 1, y0 + 1, color);
		g.fill(x0 + 1, y1 - 1, x1 - 1, y1, color);
		g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
		g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
	}

	private static float pillOverlapT(int rx0, int ry0, int rx1, int ry1, float ix0, float iy0, float ix1, float iy1) {
		float ox0 = Math.max(rx0, ix0);
		float ox1 = Math.min(rx1, ix1);
		float oy0 = Math.max(ry0, iy0);
		float oy1 = Math.min(ry1, iy1);
		float ow = Math.max(0.0F, ox1 - ox0);
		float oh = Math.max(0.0F, oy1 - oy0);
		float area = Math.max(1.0F, (float)(rx1 - rx0) * (float)(ry1 - ry0));
		float t = ow * oh / area;
		return t < 0.0F ? 0.0F : (t > 1.0F ? 1.0F : t);
	}

	private static int argbLerp(int a, int b, float t) {
		if (t <= 0.0F) return a;
		if (t >= 1.0F) return b;
		int aa = a >>> 24 & 0xFF;
		int ar = a >>> 16 & 0xFF;
		int ag = a >>> 8 & 0xFF;
		int ab = a & 0xFF;
		int ba = b >>> 24 & 0xFF;
		int br = b >>> 16 & 0xFF;
		int bg = b >>> 8 & 0xFF;
		int bb = b & 0xFF;
		int oa = aa + Math.round((ba - aa) * t);
		int or = ar + Math.round((br - ar) * t);
		int og = ag + Math.round((bg - ag) * t);
		int ob = ab + Math.round((bb - ab) * t);
		return oa << 24 | or << 16 | og << 8 | ob;
	}

	private static final class PillIndicator {
		float x0;
		float y0;
		float x1;
		float y1;
		float tx0;
		float ty0;
		float tx1;
		float ty1;
		boolean initialized;

		void setTarget(int nx0, int ny0, int nx1, int ny1) {
			tx0 = nx0;
			ty0 = ny0;
			tx1 = nx1;
			ty1 = ny1;
			if (!initialized) {
				x0 = tx0;
				y0 = ty0;
				x1 = tx1;
				y1 = ty1;
				initialized = true;
			}
		}

		void tick(long dtMs) {
			if (!initialized) return;
			float k = 1.0F - (float)Math.pow(0.5, Math.max(0L, dtMs) / 55.0);
			k = Math.max(0.0F, Math.min(1.0F, k));
			x0 += (tx0 - x0) * k;
			y0 += (ty0 - y0) * k;
			x1 += (tx1 - x1) * k;
			y1 += (ty1 - y1) * k;
		}
	}

	private static final class OffsetEditBox extends EditBox {
		private final int textYOffset;

		private OffsetEditBox(net.minecraft.client.gui.Font font, int x, int y, int width, int height, Component message, int textYOffset) {
			super(font, x, y, width, height, message);
			this.textYOffset = textYOffset;
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
			if (guiGraphics != null && textYOffset != 0) {
				guiGraphics.pose().pushMatrix();
				guiGraphics.pose().translate(0.0F, textYOffset);
				super.renderWidget(guiGraphics, mouseX, mouseY, delta);
				guiGraphics.pose().popMatrix();
			} else {
				super.renderWidget(guiGraphics, mouseX, mouseY, delta);
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
