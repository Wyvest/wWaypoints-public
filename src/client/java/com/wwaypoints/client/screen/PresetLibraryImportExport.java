package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.Minecraft;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class PresetLibraryImportExport {
	private PresetLibraryImportExport() {
	}

	static void sharePreset(PresetLibraryScreen screen, LabelPreset preset) {
		if (screen == null || preset == null || screen.minecraftClient() == null) return;
		if (LabelPresetStore.isBlockOnlyPreset(preset)) {
			screen.setStatus("Block Only cannot be shared.", 0xFFFFC36A);
			return;
		}
		String json = PresetImportExportService.buildPresetExportJson(preset);
		String defaultFile = PresetImportExportService.defaultPresetExportFileName(preset);
		screen.setStatus("Opening save dialog...", UiTheme.TEXT_MUTED);
		Minecraft mc = screen.minecraftClient();
		new Thread(() -> {
			PresetImportExportService.syncLastNativeDialogDirFromConfig();
			Path chosen = PresetImportExportService.openPresetFileDialog("Share Preset", PresetImportExportService.SAVE, defaultFile);
			mc.execute(() -> {
				if (chosen == null) {
					screen.setStatus("Share canceled.", UiTheme.TEXT_MUTED);
					return;
				}
				Path out = ExportFileUtil.ensureExtension(chosen, ".wpreset");
				PresetImportExportService.persistLastImportExportDir(out);
				try {
					Path parentDir = out.toAbsolutePath().getParent();
					if (parentDir != null) {
						Files.createDirectories(parentDir);
					}
					Files.writeString(out, json != null ? json : "");
					screen.setStatus("Saved: " + out.getFileName(), 0xFF8FE88F);
				} catch (Exception ignored) {
					screen.setStatus("Preset save failed.", 0xFFFF8A8A);
				}
			});
		}, "wwaypoints-preset-share-dialog").start();
	}

	static void browseImportPreset(PresetLibraryScreen screen) {
		if (screen == null || screen.minecraftClient() == null) return;
		screen.setStatus("Opening import dialog...", UiTheme.TEXT_MUTED);
		Minecraft mc = screen.minecraftClient();
		new Thread(() -> {
			PresetImportExportService.syncLastNativeDialogDirFromConfig();
			Path chosen = PresetImportExportService.openPresetFileDialog("Import Preset", PresetImportExportService.LOAD, "");
			mc.execute(() -> {
				if (chosen == null) {
					screen.setStatus("Import canceled.", UiTheme.TEXT_MUTED);
					return;
				}
				importPresetPath(screen, chosen);
			});
		}, "wwaypoints-preset-import-dialog").start();
	}

	static void importPresetPath(PresetLibraryScreen screen, Path path) {
		if (screen == null) return;
		if (path == null) {
			screen.setStatus("Import canceled.", UiTheme.TEXT_MUTED);
			return;
		}
		if (!Files.isRegularFile(path) || !ExportFileUtil.hasExtension(path.getFileName().toString(), ".wpreset")) {
			screen.setStatus("Drop a .wpreset file to import.", 0xFFFFC36A);
			return;
		}
		PresetImportExportService.persistLastImportExportDir(path);
		try {
			LabelPreset imported = PresetImportExportService.importPresetFile(path);
			if (imported == null) {
				screen.setStatus("Preset import failed.", 0xFFFF8A8A);
				return;
			}
			screen.setStatus("Imported: " + imported.name, 0xFF8FE88F);
			screen.importModalOpen = false;
			screen.importModalOpenedAtMs = 0L;
			screen.rebuildRows();
			screen.init();
		} catch (Exception ignored) {
			screen.setStatus("Preset import failed.", 0xFFFF8A8A);
		}
	}

	static void onFilesDrop(PresetLibraryScreen screen, List<Path> paths) {
		if (screen == null) return;
		if (paths == null || paths.isEmpty()) {
			if (!screen.importModalOpen) {
				screen.openImportModal();
			}
			screen.setStatus("Drop a .wpreset file to import.", 0xFFFFC36A);
			return;
		}
		for (Path path : paths) {
			if (path != null && Files.isRegularFile(path) && ExportFileUtil.hasExtension(path.getFileName().toString(), ".wpreset")) {
				if (!screen.importModalOpen) {
					screen.importModalOpen = true;
					screen.importModalOpenedAtMs = System.currentTimeMillis();
				}
				importPresetPath(screen, path);
				return;
			}
		}
		if (!screen.importModalOpen) {
			screen.openImportModal();
		}
		screen.setStatus("Drop a .wpreset file to import.", 0xFFFFC36A);
	}
}
