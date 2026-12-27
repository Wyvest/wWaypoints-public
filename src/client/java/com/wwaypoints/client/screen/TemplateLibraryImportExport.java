package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointTemplates;
import net.minecraft.client.Minecraft;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class TemplateLibraryImportExport {
	static final net.minecraft.resources.Identifier EXPORT_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/share.png");
	private TemplateLibraryImportExport() {
	}

	static void exportTemplate(TemplateEditorScreen screen, WaypointTemplates.Template template) {
		if (screen == null || template == null || screen.minecraftClient() == null) return;
		String json = TemplateImportExportService.buildTemplateExportJson(template);
		String defaultFile = TemplateImportExportService.defaultTemplateExportFileName(template);
		screen.setStatus("Opening save dialog...", UiTheme.TEXT_MUTED);
		Minecraft mc = screen.minecraftClient();
		new Thread(() -> {
			TemplateImportExportService.syncLastNativeDialogDirFromConfig();
			FileDialogPick chosen = TemplateImportExportService.openTemplateFileDialog("Export Template", TemplateImportExportService.SAVE, defaultFile);
			mc.execute(() -> {
				if (!chosen.isPicked()) {
					screen.setStatus("Export canceled.", UiTheme.TEXT_MUTED);
					return;
				}
				ExportFileUtil.Target target = ExportFileUtil.saveTarget(chosen, TemplateImportExportService.EXTENSION);
				Path out = target.path();
				TemplateImportExportService.persistLastImportExportDir(out);
				try {
					ExportFileUtil.writeText(target, json != null ? json : "");
					screen.setStatus("Saved: " + out.getFileName(), 0xFF8FE88F);
				} catch (FileAlreadyExistsException exists) {
					screen.setStatus(ExportFileUtil.alreadyExistsMessage(out), 0xFFFF8A8A);
				} catch (Exception ignored) {
					screen.setStatus("Template export failed.", 0xFFFF8A8A);
				}
			});
		}, "wwaypoints-template-export-dialog").start();
	}

	static void browseImportTemplate(TemplateEditorScreen screen) {
		if (screen == null || screen.minecraftClient() == null) return;
		screen.setImportStatus("Opening import dialog...", UiTheme.TEXT_MUTED);
		Minecraft mc = screen.minecraftClient();
		new Thread(() -> {
			TemplateImportExportService.syncLastNativeDialogDirFromConfig();
			Path chosen = TemplateImportExportService.openTemplateFileDialog("Import Template", TemplateImportExportService.LOAD, "").path();
			mc.execute(() -> {
				importTemplatePath(screen, chosen);
			});
		}, "wwaypoints-template-import-dialog").start();
	}

	static void importTemplatePath(TemplateEditorScreen screen, Path path) {
		if (screen == null) return;
		if (path == null) {
			screen.setImportStatus("Import canceled.", UiTheme.TEXT_MUTED);
			return;
		}
		if (!Files.isRegularFile(path) || !ExportFileUtil.hasExtension(path.getFileName().toString(), TemplateImportExportService.EXTENSION)) {
			screen.setImportStatus("Drop a .wtemplate file to import.", 0xFFFFC36A);
			return;
		}
		TemplateImportExportService.persistLastImportExportDir(path);
		try {
			String importedName = TemplateImportExportService.importTemplateFile(path);
			if (importedName == null || importedName.isBlank()) {
				screen.setImportStatus("Template import failed.", 0xFFFF8A8A);
				return;
			}
			screen.setStatus("Imported: " + importedName, 0xFF8FE88F);
			screen.closeImportModal();
			screen.reload();
			screen.selectTemplateByName(importedName);
		} catch (Exception ignored) {
			screen.setImportStatus("Template import failed.", 0xFFFF8A8A);
		}
	}

	static void onFilesDrop(TemplateEditorScreen screen, List<Path> paths) {
		if (screen == null) return;
		if (paths == null || paths.isEmpty()) {
			screen.setImportStatus("Drop a .wtemplate file to import.", 0xFFFFC36A);
			return;
		}
		for (Path path : paths) {
			if (path != null && Files.isRegularFile(path) && ExportFileUtil.hasExtension(path.getFileName().toString(), TemplateImportExportService.EXTENSION)) {
				importTemplatePath(screen, path);
				return;
			}
		}
		screen.setImportStatus("Drop a .wtemplate file to import.", 0xFFFFC36A);
	}
}
