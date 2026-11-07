package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.WaypointsClient;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import com.wwaypoints.client.compat.NativeFileDialogCompat;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class PresetImportExportService {
	static final int LOAD = FileDialog.LOAD;
	static final int SAVE = FileDialog.SAVE;
	static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	static final int PRESET_EXPORT_FORMAT_VERSION = 1;
	static volatile Path lastNativeDialogDir;

	private PresetImportExportService() {
	}
	static LabelPreset importPresetFile(Path path) throws Exception {
		if (path == null) return null;
		JsonObject root = GSON.fromJson(Files.readString(path), JsonObject.class);
		if (root == null || !"wwaypoints.labelPreset".equals(jsonString(root, "format", ""))) {
			return null;
		}
		int formatVersion = jsonInt(root, "formatVersion", 0);
		if (formatVersion < 1 || formatVersion > PRESET_EXPORT_FORMAT_VERSION) {
			return null;
		}
		JsonObject data = jsonObject(root, "presetData");
		if (data == null) return null;
		String name = jsonString(data, "name", jsonString(root, "presetName", "Imported Preset"));
		String sourceBuiltInId = jsonString(data, "sourceBuiltInId", null);
		boolean blockRender = jsonBoolean(data, "blockRender", true);
		boolean blockThroughWalls = jsonBoolean(data, "blockThroughWalls", false);
		int outlineOpacityPercent = jsonInt(data, "outlineOpacityPercent", -1);
		int fillOpacityPercent = jsonInt(data, "fillOpacityPercent", -1);
		Float outlineThickness = fromJsonObject(data, "outlineThickness", Float.class);
		ModConfig.DefaultColorRule colorRule = fromJsonObject(data, "colorRule", ModConfig.DefaultColorRule.class);
		int fixedColorRgb = jsonInt(data, "fixedColorRgb", 0xFFFFFF);
		JsonObject metadata = jsonObject(root, "metadata");
		boolean visibleInLists = metadata == null || jsonBoolean(metadata, "visibleInLists", true);
		LabelGlobals globals = fromJsonObject(data, "globals", LabelGlobals.class);
		if (globals == null) globals = new LabelGlobals();
		LabelComposition composition = fromJsonObject(data, "composition", LabelComposition.class);
		if (composition == null) return null;
		LabelCompositions.migrate(composition);
		JsonObject origin = jsonObject(data, "origin");
		String originBuiltInId = origin != null ? jsonString(origin, "builtInId", null) : null;
		String originPresetId = origin != null ? jsonString(origin, "presetId", null) : null;
		LabelGlobals originGlobals = origin != null ? fromJsonObject(origin, "globals", LabelGlobals.class) : null;
		LabelComposition originComposition = origin != null ? fromJsonObject(origin, "composition", LabelComposition.class) : null;
		if (originComposition != null) {
			LabelCompositions.migrate(originComposition);
		}
		LabelPreset imported = LabelPresetStore.importPreset(
			name,
			sourceBuiltInId,
			composition,
			globals,
			blockRender,
			visibleInLists,
			blockThroughWalls,
			outlineOpacityPercent,
			fillOpacityPercent,
			outlineThickness,
			colorRule,
			fixedColorRgb,
			originBuiltInId,
			originPresetId,
			originComposition,
			originGlobals
		);
		if (imported != null && origin != null) {
			ModConfig.DefaultColorRule originRule = fromJsonObject(origin, "colorRule", ModConfig.DefaultColorRule.class);
			Integer originRgb = fromJsonObject(origin, "fixedColorRgb", Integer.class);
			if (originRule != null && originRule != ModConfig.DefaultColorRule.INHERIT) imported.originColorRule = originRule;
			if (originRgb != null) imported.originFixedColorRgb = originRgb & 0xFFFFFF;
			LabelPresetStore.save();
		}
		return imported;
	}

	static JsonObject jsonObject(JsonObject object, String key) {
		if (object == null || key == null || !object.has(key)) return null;
		JsonElement element = object.get(key);
		return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
	}

	static String jsonString(JsonObject object, String key, String fallback) {
		if (object == null || key == null || !object.has(key)) return fallback;
		JsonElement element = object.get(key);
		if (element == null || element.isJsonNull()) return fallback;
		try {
			return element.getAsString();
		} catch (Exception ignored) {
			return fallback;
		}
	}

	static int jsonInt(JsonObject object, String key, int fallback) {
		if (object == null || key == null || !object.has(key)) return fallback;
		try {
			return object.get(key).getAsInt();
		} catch (Exception ignored) {
			return fallback;
		}
	}

	static boolean jsonBoolean(JsonObject object, String key, boolean fallback) {
		if (object == null || key == null || !object.has(key)) return fallback;
		try {
			return object.get(key).getAsBoolean();
		} catch (Exception ignored) {
			return fallback;
		}
	}

	static <T> T fromJsonObject(JsonObject object, String key, Class<T> type) {
		if (object == null || key == null || type == null || !object.has(key)) return null;
		JsonElement element = object.get(key);
		if (element == null || element.isJsonNull()) return null;
		try {
			return GSON.fromJson(element, type);
		} catch (Exception ignored) {
			return null;
		}
	}


	static String buildPresetExportJson(LabelPreset preset) {
		JsonObject root = new JsonObject();
		root.addProperty("format", "wwaypoints.labelPreset");
		root.addProperty("formatVersion", PRESET_EXPORT_FORMAT_VERSION);
		root.addProperty("exportedAtMs", System.currentTimeMillis());
		root.addProperty("presetName", preset != null && preset.name != null ? preset.name : "Preset");

		JsonObject data = new JsonObject();
		data.addProperty("name", preset != null && preset.name != null ? preset.name : "Preset");
		if (preset != null && preset.builtInId != null && !preset.builtInId.isBlank()) {
			data.addProperty("sourceBuiltInId", preset.builtInId);
		}
		data.addProperty("blockRender", preset == null || preset.blockRender);
		data.addProperty("blockThroughWalls", preset != null && preset.blockThroughWalls);
		data.addProperty("outlineOpacityPercent", preset != null ? preset.outlineOpacityPercent : -1);
		data.addProperty("fillOpacityPercent", preset != null ? preset.fillOpacityPercent : -1);
		if (preset != null && preset.outlineThickness != null && Float.isFinite(preset.outlineThickness)) {
			data.addProperty("outlineThickness", preset.outlineThickness);
		}
		data.addProperty("colorRule", preset != null && preset.colorRule != null ? preset.colorRule.name() : ModConfig.DefaultColorRule.RANDOM.name());
		data.addProperty("fixedColorRgb", preset != null ? preset.fixedColorRgb & 0xFFFFFF : 0xFFFFFF);
		data.add("globals", GSON.toJsonTree(preset != null && preset.globals != null ? LabelGlobals.copy(preset.globals) : new LabelGlobals()));
		data.add("composition", GSON.toJsonTree(sanitizedExportComposition(preset)));
		JsonObject origin = new JsonObject();
		if (preset != null && preset.originBuiltInId != null && !preset.originBuiltInId.isBlank()) {
			origin.addProperty("builtInId", preset.originBuiltInId);
		}
		if (preset != null && preset.originPresetId != null && !preset.originPresetId.isBlank()) {
			origin.addProperty("presetId", preset.originPresetId);
		}
		if (preset != null) {
			com.wwaypoints.client.LabelPresetColorService.ensureColorOrigin(preset);
			origin.addProperty("colorRule", preset.originColorRule.name());
			origin.addProperty("fixedColorRgb", preset.originFixedColorRgb);
		}
		origin.add("globals", GSON.toJsonTree(preset != null && preset.originGlobals != null ? LabelGlobals.copy(preset.originGlobals) : null));
		origin.add("composition", GSON.toJsonTree(sanitizedExportOriginComposition(preset)));
		data.add("origin", origin);
		root.add("presetData", data);

		JsonObject metadata = new JsonObject();
		metadata.addProperty("app", "wWaypoints");
		metadata.addProperty("presetFormatVersion", preset != null ? preset.formatVersion : 1);
		metadata.addProperty("visibleInLists", preset == null || preset.visibleInLists);
		root.add("metadata", metadata);
		return GSON.toJson(root);
	}

	static Object sanitizedExportComposition(LabelPreset preset) {
		if (preset == null || preset.composition == null) return null;
		var composition = LabelCompositions.deepCopy(preset.composition);
		sanitizeCompositionForExport(composition);
		return composition;
	}

	static Object sanitizedExportOriginComposition(LabelPreset preset) {
		if (preset == null || preset.originComposition == null) return null;
		var composition = LabelCompositions.deepCopy(preset.originComposition);
		sanitizeCompositionForExport(composition);
		return composition;
	}

	static void sanitizeCompositionForExport(com.wwaypoints.client.label.compose.LabelComposition composition) {
		if (composition == null) return;
		if (composition.icon != null && composition.icon.customIconFile != null && !composition.icon.customIconFile.isBlank()) {
			composition.icon.customIconFile = portableCustomIconFile(composition.icon.customIconFile);
			if (composition.icon.customIconFile.isBlank() && composition.icon.source == IconElement.Source.CUSTOM) {
				composition.icon.source = IconElement.Source.FIRST_LETTER;
			}
		}
	}

	static String portableCustomIconFile(String value) {
		if (value == null || value.isBlank()) return "";
		String s = value.trim().replace('\\', '/');
		int slash = s.lastIndexOf('/');
		if (slash >= 0) {
			s = s.substring(slash + 1);
		}
		if (s.contains(":")) {
			int colon = s.lastIndexOf(':');
			s = colon >= 0 && colon + 1 < s.length() ? s.substring(colon + 1) : "";
		}
		return s.replaceAll("[\\\\/]", "").trim();
	}

	static String defaultPresetExportFileName(LabelPreset preset) {
		String base = preset != null && preset.name != null && !preset.name.isBlank() ? preset.name.trim() : "Preset";
		base = base.replaceAll("[\\\\/:*?\"<>|]", "_").replaceAll("\\s+", " ").trim();
		if (base.isBlank()) base = "Preset";
		return base + ".wpreset";
	}

	static Path openPresetFileDialog(String title, int mode, String defaultFile) {
		FileDialogPick tiny = openTinyPresetFileDialog(title, mode, defaultFile);
		if (tiny.isPicked()) return tiny.path();
		if (tiny.isCanceled()) return null;
		FileDialogPick awt = openAwtPresetFileDialog(title, mode, defaultFile);
		if (awt.isPicked()) return awt.path();
		return awt.isCanceled() ? null : openSwingPresetFileDialog(title, mode, defaultFile);
	}

	static FileDialogPick openTinyPresetFileDialog(String title, int mode, String defaultFile) {
		try {
			Path initial = lastNativeDialogDir;
			if (initial == null) {
				try {
					initial = ModPaths.baseDir();
				} catch (Exception ignored) {
				}
			}
			String initialDir = initial != null ? initial.toAbsolutePath().toString() : null;
			String[] patterns = new String[]{"*.wpreset"};
			String filterDesc = "wWaypoints preset (*.wpreset)";
			String chosen;
			try (MemoryStack stack = MemoryStack.stackPush()) {
				PointerBuffer filterPatterns = stack.mallocPointer(patterns.length);
				for (String pattern : patterns) {
					filterPatterns.put(MemoryUtil.memAddress(stack.UTF8(pattern)));
				}
				filterPatterns.flip();
				if (mode == FileDialog.LOAD) {
					chosen = NativeFileDialogCompat.open(title, initialDir, filterPatterns, filterDesc, false);
				} else {
					String suggested = defaultFile != null && !defaultFile.isBlank() ? defaultFile : "Preset.wpreset";
					if (!ExportFileUtil.hasExtension(suggested, ".wpreset")) {
						suggested += ".wpreset";
					}
					String defaultPath = initialDir != null ? Path.of(initialDir).resolve(suggested).toString() : suggested;
					chosen = NativeFileDialogCompat.save(title, defaultPath, filterPatterns, filterDesc);
				}
			}
			if (chosen == null || chosen.isBlank()) return FileDialogPick.canceled();
			Path picked = Path.of(chosen);
			Path parent = picked.toAbsolutePath().getParent();
			if (parent != null) lastNativeDialogDir = parent;
			return FileDialogPick.picked(picked);
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
	}

	static FileDialogPick openAwtPresetFileDialog(String title, int mode, String defaultFile) {
		AtomicReference<Path> chosen = new AtomicReference<>(null);
		AtomicBoolean canceled = new AtomicBoolean(false);
		try {
			if (GraphicsEnvironment.isHeadless()) return FileDialogPick.failed();
			EventQueue.invokeAndWait(() -> {
				Frame owner = new Frame();
				owner.setUndecorated(true);
				owner.setAlwaysOnTop(true);
				try {
					owner.setVisible(true);
					owner.toFront();
					owner.requestFocus();
				} catch (Exception ignored) {
				}
				FileDialog dialog = new FileDialog(owner, title, mode);
				try {
					dialog.setAlwaysOnTop(true);
					dialog.setModal(true);
					if (lastNativeDialogDir != null) {
						dialog.setDirectory(lastNativeDialogDir.toAbsolutePath().toString());
					}
					if (defaultFile != null && !defaultFile.isBlank()) {
						dialog.setFile(defaultFile);
					}
					dialog.setFilenameFilter((dir, name) -> mode == FileDialog.SAVE || ExportFileUtil.hasExtension(name, ".wpreset"));
					dialog.setVisible(true);
					String file = dialog.getFile();
					String dir = dialog.getDirectory();
					if (file == null || dir == null) {
						canceled.set(true);
						return;
					}
					Path picked = Path.of(dir).resolve(file);
					chosen.set(picked);
					Path parent = picked.toAbsolutePath().getParent();
					if (parent != null) lastNativeDialogDir = parent;
				} finally {
					dialog.dispose();
					owner.dispose();
				}
			});
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
		Path picked = chosen.get();
		if (picked != null) return FileDialogPick.picked(picked);
		return canceled.get() ? FileDialogPick.canceled() : FileDialogPick.failed();
	}

	static Path openSwingPresetFileDialog(String title, int mode, String defaultFile) {
		try {
			if (GraphicsEnvironment.isHeadless()) return null;
			JFileChooser chooser = new JFileChooser();
			if (lastNativeDialogDir != null) {
				chooser.setCurrentDirectory(lastNativeDialogDir.toFile());
			}
			chooser.setDialogTitle(title);
			chooser.setFileFilter(new FileNameExtensionFilter("wWaypoints preset (*.wpreset)", "wpreset"));
			if (mode == FileDialog.SAVE && defaultFile != null && !defaultFile.isBlank()) {
				chooser.setSelectedFile(Path.of(defaultFile).toFile());
			}
			int result = mode == FileDialog.SAVE ? chooser.showSaveDialog(null) : chooser.showOpenDialog(null);
			if (result != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) return null;
			Path picked = chooser.getSelectedFile().toPath();
			Path parent = picked.toAbsolutePath().getParent();
			if (parent != null) lastNativeDialogDir = parent;
			return picked;
		} catch (Throwable ignored) {
			return null;
		}
	}

	static void syncLastNativeDialogDirFromConfig() {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null && cfg.importExportLastFolder != null && !cfg.importExportLastFolder.isBlank()) {
			try {
				lastNativeDialogDir = Path.of(cfg.importExportLastFolder);
			} catch (Exception ignored) {
			}
		}
	}

	static void persistLastImportExportDir(Path pickedFile) {
		if (pickedFile == null) return;
		Path dir = pickedFile.toAbsolutePath().getParent();
		if (dir == null) return;
		lastNativeDialogDir = dir;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			cfg.importExportLastFolder = dir.toString();
			WaypointsClient.saveConfig();
		}
	}

	private enum FileDialogPickKind {
		PICKED,
		CANCELED,
		FAILED
	}

	private record FileDialogPick(FileDialogPickKind kind, Path path) {
		static FileDialogPick picked(Path path) {
			return new FileDialogPick(FileDialogPickKind.PICKED, path);
		}

		static FileDialogPick canceled() {
			return new FileDialogPick(FileDialogPickKind.CANCELED, null);
		}

		static FileDialogPick failed() {
			return new FileDialogPick(FileDialogPickKind.FAILED, null);
		}

		private boolean isPicked() {
			return kind == FileDialogPickKind.PICKED && path != null;
		}

		private boolean isCanceled() {
			return kind == FileDialogPickKind.CANCELED;
		}
	}
}
