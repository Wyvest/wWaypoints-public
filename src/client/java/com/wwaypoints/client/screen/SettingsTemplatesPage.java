package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointTemplates;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

final class SettingsTemplatesPage {
	private static final int ROW_H = PresetLibraryScreen.MY_PRESET_ROW_H;
	private static final int ROW_ACTION_SIZE = 28;
	private static final int ROW_ACTION_GAP = 10;
	private static final int ROW_SHARE_W = 88;
	private static final int ROW_EDIT_W = 80;
	private static final int ROW_DELETE_W = 92;
	private static final int NAME_FIELD_H = 20;
	private static final int FOOTER_INSET = 8;
	private static final int FOOTER_IMPORT_W = 88;

	private SettingsTemplatesPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = SettingsContentRows.addHeader(screen, startY, "Templates");
		screen.templates = new ArrayList<>(WaypointTemplates.all());
		if (screen.templatesSelectedIdx >= screen.templates.size()) {
			screen.templatesSelectedIdx = -1;
		}
		screen.templatesRowWidgets.clear();
		screen.templatesRenameBox = null;
		closeContextMenu(screen);

		int footerH = PresetLibraryScreen.MY_PRESET_FOOTER_BUTTON_H;
		int listY = y + 24;
		int footerY = footerY(screen, footerH);
		int listH = Math.max(ROW_H, footerY - 30 - listY);
		screen.templatesRowH = ROW_H;
		screen.templatesVisibleRows = Math.max(1, listH / screen.templatesRowH);
		screen.templatesScrollRow = UiListViewport.clampScrollRow(screen.templatesScrollRow, screen.templates.size(), screen.templatesVisibleRows);
		screen.templatesListX = screen.panelLeft();
		screen.templatesListY = listY;
		screen.templatesListW = screen.panelWidth();
		screen.templatesListH = listH;

		PresetActionButton importButton = new PresetActionButton(
			screen.panelRight() - FOOTER_INSET - FOOTER_IMPORT_W,
			footerY,
			FOOTER_IMPORT_W,
			footerH,
			Component.literal("Import"),
			PresetLibraryScreen.IMPORT_ICON,
			() -> openImportModal(screen),
			false
		);
		screen.addSettingsWidget(importButton);

		initTemplateRowWidgets(screen);
	}

	static boolean isMouseOverList(SettingsScreen screen, double mouseX, double mouseY) {
		return screen.page == SettingsScreen.Page.TEMPLATES
			&& screen.templatesListW > 0
			&& screen.templatesListH > 0
			&& TemplateListUi.contains(mouseX, mouseY, screen.templatesListX, screen.templatesListY, screen.templatesListW, screen.templatesListH);
	}

	static int indexAt(SettingsScreen screen, double mouseX, double mouseY) {
		if (!isMouseOverList(screen, mouseX, mouseY)) {
			return -1;
		}
		return TemplateListUi.indexAt(mouseY, screen.templatesListY, screen.templatesRowH, screen.templatesVisibleRows, screen.templatesScrollRow, screen.templates.size());
	}

	static boolean handlePageClick(SettingsScreen screen, MouseButtonEvent scaled, boolean doubleClick) {
		if (screen.page != SettingsScreen.Page.TEMPLATES || scaled == null) {
			return false;
		}
		if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && screen.templatesRenameBox != null && screen.templatesEditingName != null) {
			if (screen.templatesRenameBox.isMouseOver(scaled.x(), scaled.y())) {
				return false;
			}
			commitInlineRename(screen);
		}
		if (scaled.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return isMouseOverList(screen, scaled.x(), scaled.y());
		}
		if (isOverVisibleRowAction(screen, scaled.x(), scaled.y())) {
			return false;
		}
		if (!isMouseOverList(screen, scaled.x(), scaled.y())) {
			return false;
		}

		int idx = indexAt(screen, scaled.x(), scaled.y());
		if (idx < 0 || idx >= screen.templates.size()) {
			return true;
		}
		screen.templatesSelectedIdx = idx;
		WaypointTemplates.Template template = screen.templates.get(idx);
		if (isMouseOverDragHandle(screen, scaled.x(), scaled.y(), idx)) {
			beginDrag(screen, idx, scaled.y(), template);
			return true;
		}
		if (isMouseOverTemplateName(screen, scaled.x(), scaled.y(), idx)) {
			long now = System.currentTimeMillis();
			boolean timedDoubleClick = template != null
				&& template.name != null
				&& template.name.equals(screen.templatesLastNameClick)
				&& now - screen.templatesLastNameClickMs <= 450L;
			screen.templatesLastNameClick = template != null ? template.name : null;
			screen.templatesLastNameClickMs = now;
			if (doubleClick || timedDoubleClick) {
				beginInlineRename(screen, template);
				return true;
			}
			beginDrag(screen, idx, scaled.y(), template);
		}
		return true;
	}

	static boolean handleDrag(SettingsScreen screen, MouseButtonEvent scaled) {
		if (screen.page != SettingsScreen.Page.TEMPLATES
			|| scaled == null
			|| scaled.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT
			|| !screen.templatesDragActive
			|| screen.templatesDragStartIdx < 0
			|| screen.templates.isEmpty()) {
			return false;
		}
		screen.templatesDragCurrentY = scaled.y();
		if (!screen.templatesDragMoved && Math.abs(scaled.y() - screen.templatesDragStartY) > 6.0) {
			screen.templatesDragMoved = true;
		}
		if (screen.templatesDragMoved) {
			maybeAutoScrollForDrag(screen, scaled.y());
			int idx = indexForDrag(screen, scaled.y());
			if (idx >= 0) {
				screen.templatesDragTargetIdx = idx;
			}
		}
		return true;
	}

	static void finishDrag(SettingsScreen screen) {
		if (screen.templatesDragActive && screen.templatesDragMoved && screen.templatesDraggingName != null && screen.templatesDragTargetIdx >= 0) {
			WaypointTemplates.moveTemplateToIndex(screen.templatesDraggingName, screen.templatesDragTargetIdx);
			screen.templatesSelectedIdx = Mth.clamp(screen.templatesDragTargetIdx, 0, Math.max(0, screen.templates.size() - 1));
			clearTemplateDrag(screen);
			screen.init();
			return;
		}
		clearTemplateDrag(screen);
	}

	static boolean handleInlineRenameKey(SettingsScreen screen, KeyEvent event) {
		if (screen.page != SettingsScreen.Page.TEMPLATES || screen.templatesEditingName == null || event == null) {
			return false;
		}
		if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
			commitInlineRename(screen);
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
			cancelInlineRename(screen);
			return true;
		}
		return false;
	}

	static boolean handleImportModalKey(SettingsScreen screen, KeyEvent event) {
		if (screen.page != SettingsScreen.Page.TEMPLATES || !screen.templatesImportModalOpen || event == null) {
			return false;
		}
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
			closeImportModal(screen);
		}
		return true;
	}

	static WaypointTemplates.Template selected(SettingsScreen screen) {
		return screen.templatesSelectedIdx >= 0 && screen.templatesSelectedIdx < screen.templates.size() ? screen.templates.get(screen.templatesSelectedIdx) : null;
	}

	static void renameSelected(SettingsScreen screen) {
		beginInlineRename(screen, selected(screen));
	}

	static void editSelectedGroup(SettingsScreen screen) {
		WaypointTemplates.Template t = selected(screen);
		if (t != null && t.name != null) {
			ScreenPopupHost.open(screen, new TemplateGroupSettingsScreen(screen, t.name, screen::init));
		}
	}

	static void deleteSelected(SettingsScreen screen) {
		WaypointTemplates.Template t = selected(screen);
		if (t != null && t.name != null) {
			ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen,
				Component.literal("Delete template?"),
				Component.literal("This cannot be undone."),
				confirmed -> {
				if (confirmed) {
					WaypointTemplates.deleteTemplate(t.name);
					screen.templatesSelectedIdx = -1;
					screen.init();
				}
			}));
		}
	}

	static void exportSelected(SettingsScreen screen) {
		WaypointTemplates.Template t = selected(screen);
		if (screen == null || t == null) {
			return;
		}
		String json = TemplateImportExportService.buildTemplateExportJson(t);
		String defaultFile = TemplateImportExportService.defaultTemplateExportFileName(t);
		screen.showStatus(Component.literal("Opening save dialog..."), ChatFormatting.GRAY);
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		new Thread(() -> {
			TemplateImportExportService.syncLastNativeDialogDirFromConfig();
			Path chosen = TemplateImportExportService.openTemplateFileDialog("Export Template", TemplateImportExportService.SAVE, defaultFile);
			mc.execute(() -> {
				if (chosen == null) {
					screen.showStatus(Component.literal("Export canceled."), ChatFormatting.GRAY);
					return;
				}
				Path out = ExportFileUtil.ensureExtension(chosen, TemplateImportExportService.EXTENSION);
				TemplateImportExportService.persistLastImportExportDir(out);
				try {
					Path parentDir = out.toAbsolutePath().getParent();
					if (parentDir != null) {
						Files.createDirectories(parentDir);
					}
					Files.writeString(out, json != null ? json : "");
					screen.showStatus(Component.literal("Saved: " + out.getFileName()), ChatFormatting.GREEN);
				} catch (Exception ignored) {
					screen.showStatus(Component.literal("Template export failed."), ChatFormatting.RED);
				}
			});
		}, "wwaypoints-template-settings-export-dialog").start();
	}

	static void openImportModal(SettingsScreen screen) {
		if (screen == null) {
			return;
		}
		screen.templatesImportModalOpen = true;
		screen.templatesImportModalOpenedAtMs = System.currentTimeMillis();
	}

	static void closeImportModal(SettingsScreen screen) {
		if (screen == null) {
			return;
		}
		screen.templatesImportModalOpen = false;
		screen.templatesImportModalOpenedAtMs = 0L;
	}

	static void browseImportTemplate(SettingsScreen screen) {
		if (screen == null) {
			return;
		}
		screen.showStatus(Component.literal("Opening import dialog..."), ChatFormatting.GRAY);
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		new Thread(() -> {
			TemplateImportExportService.syncLastNativeDialogDirFromConfig();
			Path chosen = TemplateImportExportService.openTemplateFileDialog("Import Template", TemplateImportExportService.LOAD, "");
			mc.execute(() -> {
				if (chosen == null) {
					screen.showStatus(Component.literal("Import canceled."), ChatFormatting.GRAY);
					return;
				}
				importTemplatePath(screen, chosen);
			});
		}, "wwaypoints-template-settings-import-dialog").start();
	}

	static void importTemplatePath(SettingsScreen screen, Path path) {
		if (screen == null) {
			return;
		}
		if (path == null || !Files.isRegularFile(path) || !ExportFileUtil.hasExtension(path.getFileName().toString(), TemplateImportExportService.EXTENSION)) {
			screen.showStatus(Component.literal("Choose a .wtemplate file to import."), ChatFormatting.YELLOW);
			return;
		}
		TemplateImportExportService.persistLastImportExportDir(path);
		try {
			String importedName = TemplateImportExportService.importTemplateFile(path);
			if (importedName == null || importedName.isBlank()) {
				screen.showStatus(Component.literal("Template import failed."), ChatFormatting.RED);
				return;
			}
			closeImportModal(screen);
			screen.showStatus(Component.literal("Imported: " + importedName), ChatFormatting.GREEN);
			screen.templates = new ArrayList<>(WaypointTemplates.all());
			for (int i = 0; i < screen.templates.size(); i++) {
				WaypointTemplates.Template template = screen.templates.get(i);
				if (template != null && importedName.equalsIgnoreCase(template.name)) {
					screen.templatesSelectedIdx = i;
					break;
				}
			}
			screen.init();
		} catch (Exception ignored) {
			screen.showStatus(Component.literal("Template import failed."), ChatFormatting.RED);
		}
	}

	static void onFilesDrop(SettingsScreen screen, List<Path> paths) {
		if (screen == null || paths == null) {
			return;
		}
		for (Path path : paths) {
			if (path != null && Files.isRegularFile(path)
				&& ExportFileUtil.hasExtension(path.getFileName().toString(), TemplateImportExportService.EXTENSION)) {
				importTemplatePath(screen, path);
				return;
			}
		}
		openImportModal(screen);
		screen.showStatus(Component.literal("Drop a .wtemplate file to import."), ChatFormatting.YELLOW);
	}

	static boolean handleImportModalClick(SettingsScreen screen, MouseButtonEvent scaled) {
		if (screen == null || scaled == null || screen.page != SettingsScreen.Page.TEMPLATES || !screen.templatesImportModalOpen) {
			return false;
		}
		if (scaled.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return true;
		}
		int modalW = importModalW(screen);
		int modalH = importModalH(screen);
		int x = importModalX(screen, modalW);
		int y = importModalY(screen, modalH);
		ImportDropModalUi.Action action = ImportDropModalUi.click(x, y, modalW, modalH, scaled.x(), scaled.y(), scaled.button());
		switch (action) {
			case BROWSE -> browseImportTemplate(screen);
			case CLOSE -> closeImportModal(screen);
			default -> {
			}
		}
		return true;
	}

	static void openContextMenu(SettingsScreen screen, int x, int y) {
		closeContextMenu(screen);
	}

	static void closeContextMenu(SettingsScreen screen) {
	}

	static void renderContextMenu(SettingsScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
	}

	static void renderImportModal(SettingsScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
		if (screen == null || !screen.templatesImportModalOpen) {
			return;
		}
		int modalW = importModalW(screen);
		int modalH = importModalH(screen);
		int x = importModalX(screen, modalW);
		int y = importModalY(screen, modalH);
		ImportDropModalUi.render(
			graphics,
			screen.screenFont(),
			screen.panelLeft,
			screen.contentTop,
			screen.panelWidth(),
			screen.contentBottom - screen.contentTop,
			x,
			y,
			modalW,
			modalH,
			screen.templatesImportModalOpenedAtMs,
			mouseX,
			mouseY,
			"Import Template",
			"Drag and drop your .wtemplate file here"
		);
	}

	static void renderList(SettingsScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (screen.templatesListW <= 0 || screen.templatesListH <= 0) {
			return;
		}
		Font font = screen.screenFont();
		int subtitleY = screen.templatesListY - 18;
		guiGraphics.drawString(font, Component.literal("Manage, reorder, and share your templates."), screen.templatesListX + 8, subtitleY, UiTheme.TEXT_MUTED, false);

		MyPresetRowLayout layout = templateRowLayout(screen);
		int rowX = layout.rowX();
		int rowW = layout.rowW();
		int rowsTop = screen.templatesListY;
		int rowsBottom = screen.templatesListY + screen.templatesListH;
		if (screen.templates.isEmpty()) {
			TemplateListUi.renderEmpty(guiGraphics, font, "No templates yet. Create one from a waypoint group.", rowX + rowW / 2, rowsTop + screen.templatesListH / 2);
			updateTemplateRowWidgetPositions(screen);
			return;
		}

		pruneTemplateAnimations(screen);
		int nameMaxW = Math.max(0, layout.nameRight() - layout.nameX());
		guiGraphics.enableScissor(rowX, rowsTop, rowX + rowW + 8, rowsBottom);
		for (int i = 0; i < screen.templates.size(); i++) {
			WaypointTemplates.Template template = screen.templates.get(i);
			int visualIndex = visualTemplateIndex(screen, i, template);
			int y = (int)Math.round(animatedTemplateRowY(screen, template, templateRowTop(screen, visualIndex)));
			if (y + ROW_H < rowsTop || y > rowsBottom) {
				continue;
			}
			boolean dragging = template != null && template.name != null && template.name.equals(screen.templatesDraggingName) && screen.templatesDragMoved;
			if (dragging) {
				continue;
			}
			boolean hovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= y && mouseY <= y + ROW_H - 4;
			int bg = hovered ? 0x4A202831 : 0x3813171B;
			guiGraphics.fill(rowX, y, rowX + rowW, y + ROW_H - 4, bg);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, rowX, y, rowW, ROW_H - 4, hovered ? UiTheme.CONTROL_BORDER_HOVER : 0x604F5964);

			if (template == null) {
				continue;
			}
			renderDragDots(guiGraphics, layout.dragX(), y + 26, 0xFF7F8994);
			int previewY = y + (ROW_H - 4 - layout.previewSize()) / 2;
			TemplatePreviewRenderer.renderPreviewBox(guiGraphics, template, layout.previewX(), previewY, layout.previewSize());
			String name = template.name != null ? template.name : "Template";
			if (nameMaxW > 0 && (screen.templatesEditingName == null || !name.equals(screen.templatesEditingName))) {
				guiGraphics.drawString(font, Component.literal(ellipsize(font, name, nameMaxW)), layout.nameX(), y + (ROW_H - font.lineHeight) / 2 - 1, UiTheme.TEXT, false);
			}
		}
		renderTemplateDragPreview(screen, guiGraphics, nameMaxW);
		guiGraphics.disableScissor();
		renderTemplateScrollbar(screen, guiGraphics);
		updateTemplateRowWidgetPositions(screen);
		renderFooterHint(screen, guiGraphics);
	}

	private static void initTemplateRowWidgets(SettingsScreen screen) {
		MyPresetRowLayout layout = templateRowLayout(screen);
		for (int i = 0; i < screen.templates.size(); i++) {
			WaypointTemplates.Template template = screen.templates.get(i);
			String key = templateKey(i, template);
			int rowY = templateRowTop(screen, i);
			WaypointTemplates.Template captured = template;

			PresetActionButton share = new PresetActionButton(
				layout.shareX(), rowY + (ROW_H - ROW_ACTION_SIZE) / 2, layout.shareW(), ROW_ACTION_SIZE,
				Component.literal("Share"),
				PresetLibraryScreen.SHARE_ICON,
				() -> {
					selectTemplate(screen, captured);
					exportSelected(screen);
				},
				false
			);
			registerTemplateRowWidget(screen, key, share);
			screen.addSettingsWidget(share);

			PresetActionButton edit = new PresetActionButton(
				layout.editX(), rowY + (ROW_H - ROW_ACTION_SIZE) / 2, layout.editW(), ROW_ACTION_SIZE,
				Component.literal("Edit"),
				PresetLibraryScreen.EDIT_ICON,
				() -> {
					selectTemplate(screen, captured);
					editSelectedGroup(screen);
				},
				false
			);
			registerTemplateRowWidget(screen, key, edit);
			screen.addSettingsWidget(edit);

			PresetActionButton delete = new PresetActionButton(
				layout.deleteX(), rowY + (ROW_H - ROW_ACTION_SIZE) / 2, layout.deleteW(), ROW_ACTION_SIZE,
				Component.literal("Delete"),
				PresetLibraryScreen.DELETE_ICON,
				() -> {
					selectTemplate(screen, captured);
					deleteSelected(screen);
				},
				true
			);
			registerTemplateRowWidget(screen, key, delete);
			screen.addSettingsWidget(delete);
			initInlineRenameBox(screen, captured, layout, rowY, Math.max(80, layout.nameRight() - layout.nameX()));
		}
		updateTemplateRowWidgetPositions(screen);
	}

	private static MyPresetRowLayout templateRowLayout(SettingsScreen screen) {
		int rowX = screen.templatesListX + 8;
		int rowW = Math.max(1, screen.templatesListW - 16);
		int actionRight = rowX + rowW - 14;
		int deleteX = actionRight - ROW_DELETE_W;
		int editX = deleteX - ROW_ACTION_GAP - ROW_EDIT_W;
		int shareX = editX - ROW_ACTION_GAP - ROW_SHARE_W;
		int previewSize = 60;
		int previewX = rowX + 64;
		int dragX = rowX + 18;
		int nameX = previewX + previewSize + 16;
		int nameRight = shareX - 18;
		return new MyPresetRowLayout(
			rowX, rowW, dragX, previewX, previewSize, nameX, nameRight,
			shareX, 0,
			shareX, 0, shareX, 0, editX, ROW_EDIT_W, shareX, ROW_SHARE_W, deleteX, ROW_DELETE_W
		);
	}

	private static int templateRowTop(SettingsScreen screen, int index) {
		return screen.templatesListY + index * ROW_H - screen.templatesScrollRow * ROW_H;
	}

	private static int visualTemplateIndex(SettingsScreen screen, int index, WaypointTemplates.Template template) {
		if (!screen.templatesDragMoved || screen.templatesDraggingName == null || screen.templatesDragStartIdx < 0 || screen.templatesDragTargetIdx < 0) {
			return index;
		}
		if (template != null && template.name != null && screen.templatesDraggingName.equals(template.name)) {
			return screen.templatesDragTargetIdx;
		}
		if (screen.templatesDragTargetIdx > screen.templatesDragStartIdx && index > screen.templatesDragStartIdx && index <= screen.templatesDragTargetIdx) {
			return index - 1;
		}
		if (screen.templatesDragTargetIdx < screen.templatesDragStartIdx && index >= screen.templatesDragTargetIdx && index < screen.templatesDragStartIdx) {
			return index + 1;
		}
		return index;
	}

	private static double animatedTemplateRowY(SettingsScreen screen, WaypointTemplates.Template template, int targetY) {
		String key = templateKey(-1, template);
		if (key == null || key.isBlank()) {
			return targetY;
		}
		if (!UiAnimations.enabled()) {
			screen.templatesAnimatedRows.put(key, (double)targetY);
			return targetY;
		}
		double current = screen.templatesAnimatedRows.getOrDefault(key, (double)targetY);
		double next = current + ((double)targetY - current) * 0.14;
		if (Math.abs(next - targetY) < 0.35) {
			next = targetY;
		}
		screen.templatesAnimatedRows.put(key, next);
		return next;
	}

	private static void pruneTemplateAnimations(SettingsScreen screen) {
		HashSet<String> keys = new HashSet<>();
		for (int i = 0; i < screen.templates.size(); i++) {
			keys.add(templateKey(i, screen.templates.get(i)));
		}
		screen.templatesAnimatedRows.keySet().removeIf(key -> !keys.contains(key));
	}

	private static void initInlineRenameBox(SettingsScreen screen, WaypointTemplates.Template template, MyPresetRowLayout layout, int rowY, int renameW) {
		if (template == null || template.name == null || !template.name.equals(screen.templatesEditingName)) {
			return;
		}
		String renameValue = template.name;
		int inlineRenameW = Math.min(renameW, Math.max(Math.min(118, renameW), screen.screenFont().width(renameValue) + 34));
		screen.templatesRenameBox = new EditBox(
			screen.screenFont(),
			layout.nameX() - 4,
			rowY + (ROW_H - NAME_FIELD_H) / 2,
			inlineRenameW,
			NAME_FIELD_H,
			Component.literal("Template name")
		);
		screen.templatesRenameBox.setMaxLength(64);
		screen.templatesRenameBox.setBordered(true);
		screen.templatesRenameBox.setValue(renameValue);
		screen.templatesRenameBox.setCursorPosition(screen.templatesRenameBox.getValue().length());
		screen.templatesRenameBox.setHighlightPos(screen.templatesRenameBox.getCursorPosition());
		screen.addSettingsWidget(screen.templatesRenameBox);
		screen.setFocused(screen.templatesRenameBox);
		screen.templatesRenameBox.setFocused(true);
	}

	private static void beginInlineRename(SettingsScreen screen, WaypointTemplates.Template template) {
		if (template == null || template.name == null || template.name.isBlank()) {
			return;
		}
		clearTemplateDrag(screen);
		screen.templatesEditingName = template.name;
		screen.init();
	}

	private static void commitInlineRename(SettingsScreen screen) {
		if (screen.templatesEditingName == null || screen.templatesRenameBox == null) {
			screen.templatesEditingName = null;
			screen.templatesRenameBox = null;
			return;
		}
		String oldName = screen.templatesEditingName;
		String value = screen.templatesRenameBox.getValue() != null ? screen.templatesRenameBox.getValue().trim() : "";
		screen.templatesEditingName = null;
		screen.templatesRenameBox = null;
		if (!value.isEmpty()) {
			WaypointTemplates.renameTemplate(oldName, value);
			screen.templates = new ArrayList<>(WaypointTemplates.all());
			selectTemplateByName(screen, value);
		}
		screen.init();
	}

	private static void cancelInlineRename(SettingsScreen screen) {
		screen.templatesEditingName = null;
		screen.templatesRenameBox = null;
		screen.init();
	}

	private static void registerTemplateRowWidget(SettingsScreen screen, String key, AbstractWidget widget) {
		if (key != null && widget != null) {
			screen.templatesRowWidgets.computeIfAbsent(key, ignored -> new ArrayList<>()).add(widget);
		}
	}

	private static String templateKey(int index, WaypointTemplates.Template template) {
		if (template != null && template.name != null && !template.name.isBlank()) {
			return template.name;
		}
		return "#" + index;
	}

	private static void selectTemplate(SettingsScreen screen, WaypointTemplates.Template template) {
		if (template == null) {
			return;
		}
		for (int i = 0; i < screen.templates.size(); i++) {
			WaypointTemplates.Template current = screen.templates.get(i);
			if (current == template || (template.name != null && current != null && template.name.equals(current.name))) {
				screen.templatesSelectedIdx = i;
				return;
			}
		}
	}

	private static void selectTemplateByName(SettingsScreen screen, String name) {
		if (name == null || name.isBlank()) {
			return;
		}
		for (int i = 0; i < screen.templates.size(); i++) {
			WaypointTemplates.Template template = screen.templates.get(i);
			if (template != null && template.name != null && template.name.equalsIgnoreCase(name)) {
				screen.templatesSelectedIdx = i;
				if (screen.templatesSelectedIdx < screen.templatesScrollRow) {
					screen.templatesScrollRow = screen.templatesSelectedIdx;
				} else if (screen.templatesSelectedIdx >= screen.templatesScrollRow + screen.templatesVisibleRows) {
					screen.templatesScrollRow = screen.templatesSelectedIdx - screen.templatesVisibleRows + 1;
				}
				screen.templatesScrollRow = UiListViewport.clampScrollRow(screen.templatesScrollRow, screen.templates.size(), screen.templatesVisibleRows);
				return;
			}
		}
	}

	private static void updateTemplateRowWidgetPositions(SettingsScreen screen) {
		if (screen.templatesRowWidgets.isEmpty()) {
			return;
		}
		int rowsTop = screen.templatesListY;
		int rowsBottom = screen.templatesListY + screen.templatesListH;
		for (int i = 0; i < screen.templates.size(); i++) {
			WaypointTemplates.Template template = screen.templates.get(i);
			String key = templateKey(i, template);
			List<AbstractWidget> widgets = screen.templatesRowWidgets.get(key);
			if (widgets == null || widgets.isEmpty()) {
				continue;
			}
			int visualIndex = visualTemplateIndex(screen, i, template);
			int rowY = (int)Math.round(animatedTemplateRowY(screen, template, templateRowTop(screen, visualIndex)));
			boolean dragging = template != null && template.name != null && template.name.equals(screen.templatesDraggingName) && screen.templatesDragMoved;
			boolean intersects = !dragging && rowY + ROW_H - 4 > rowsTop && rowY < rowsBottom;
			for (AbstractWidget widget : widgets) {
				if (widget == null) {
					continue;
				}
				widget.visible = intersects;
				if (!intersects) {
					continue;
				}
				widget.setY(rowY + (ROW_H - widget.getHeight()) / 2);
				if (widget instanceof PresetActionButton actionButton) {
					actionButton.setVerticalClip(rowsTop, rowsBottom);
				}
			}
		}
	}

	private static boolean isOverVisibleRowAction(SettingsScreen screen, double mouseX, double mouseY) {
		for (List<AbstractWidget> widgets : screen.templatesRowWidgets.values()) {
			for (AbstractWidget widget : widgets) {
				if (widget != null && widget.visible && widget.isMouseOver(mouseX, mouseY)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isMouseOverDragHandle(SettingsScreen screen, double mouseX, double mouseY, int idx) {
		if (idx < 0 || idx >= screen.templates.size()) {
			return false;
		}
		MyPresetRowLayout layout = templateRowLayout(screen);
		int rowY = templateRowTop(screen, idx);
		int handleRight = layout.previewX() + layout.previewSize() + 8;
		return mouseX >= layout.rowX() && mouseX <= handleRight && mouseY >= rowY && mouseY <= rowY + ROW_H - 4;
	}

	private static boolean isMouseOverTemplateName(SettingsScreen screen, double mouseX, double mouseY, int idx) {
		if (idx < 0 || idx >= screen.templates.size()) {
			return false;
		}
		MyPresetRowLayout layout = templateRowLayout(screen);
		int rowY = templateRowTop(screen, idx);
		return mouseX >= layout.nameX() - 8 && mouseX <= layout.nameRight() + 8 && mouseY >= rowY && mouseY <= rowY + ROW_H - 4;
	}

	private static void beginDrag(SettingsScreen screen, int idx, double mouseY, WaypointTemplates.Template template) {
		screen.templatesDragActive = true;
		screen.templatesDragMoved = false;
		screen.templatesDragStartIdx = idx;
		screen.templatesDragTargetIdx = idx;
		screen.templatesDragStartY = mouseY;
		screen.templatesDragCurrentY = mouseY;
		screen.templatesDraggingName = template != null ? template.name : null;
	}

	private static int indexForDrag(SettingsScreen screen, double mouseY) {
		if (screen.templates.isEmpty() || screen.templatesRowH <= 0) {
			return -1;
		}
		int row = (int)((mouseY - screen.templatesListY) / screen.templatesRowH);
		row = Mth.clamp(row, 0, Math.max(0, screen.templatesVisibleRows - 1));
		return Mth.clamp(screen.templatesScrollRow + row, 0, screen.templates.size() - 1);
	}

	private static void maybeAutoScrollForDrag(SettingsScreen screen, double mouseY) {
		int maxRow = UiListViewport.maxScrollRow(screen.templates.size(), screen.templatesVisibleRows);
		int edge = 38;
		if (mouseY <= screen.templatesListY + edge && screen.templatesScrollRow > 0) {
			screen.templatesScrollRow = Math.max(0, screen.templatesScrollRow - 1);
		} else if (mouseY >= screen.templatesListY + screen.templatesListH - edge && screen.templatesScrollRow < maxRow) {
			screen.templatesScrollRow = Math.min(maxRow, screen.templatesScrollRow + 1);
		}
	}

	private static void clearTemplateDrag(SettingsScreen screen) {
		screen.templatesDragActive = false;
		screen.templatesDragMoved = false;
		screen.templatesDragStartIdx = -1;
		screen.templatesDragTargetIdx = -1;
		screen.templatesDragStartY = 0.0;
		screen.templatesDragCurrentY = 0.0;
		screen.templatesDraggingName = null;
	}

	private static void renderTemplateScrollbar(SettingsScreen screen, GuiGraphics graphics) {
		if (screen.templates.size() <= screen.templatesVisibleRows) {
			return;
		}
		int trackX = screen.templatesListX + screen.templatesListW - 6;
		int trackY = screen.templatesListY;
		int trackH = Math.max(24, screen.templatesListH);
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackY, trackH, screen.templatesVisibleRows, screen.templates.size(), screen.templatesScrollRow, 24);
		if (thumb == null) {
			return;
		}
		graphics.fill(trackX, trackY, trackX + 4, trackY + trackH, 0x301D232A);
		graphics.fill(trackX, thumb.y(), trackX + 4, thumb.y() + thumb.height(), 0xAA7A8490);
	}

	private static void renderTemplateDragPreview(SettingsScreen screen, GuiGraphics graphics, int nameW) {
		if (screen.templatesDraggingName == null || !screen.templatesDragMoved || screen.templatesDragTargetIdx < 0) {
			return;
		}
		MyPresetRowLayout layout = templateRowLayout(screen);
		int targetY = templateRowTop(screen, Math.max(0, screen.templatesDragTargetIdx));
		graphics.fill(layout.rowX() + 4, targetY - 2, layout.rowX() + layout.rowW() - 4, targetY + 1, UiTheme.ACCENT);
		WaypointTemplates.Template dragging = null;
		for (WaypointTemplates.Template template : screen.templates) {
			if (template != null && screen.templatesDraggingName.equals(template.name)) {
				dragging = template;
				break;
			}
		}
		if (dragging == null) {
			return;
		}
		int y = (int)Math.round(screen.templatesDragCurrentY - ROW_H / 2.0);
		y = Math.max(templateRowTop(screen, 0), Math.min(screen.templatesListY + screen.templatesListH - ROW_H, y));
		graphics.fill(layout.rowX(), y, layout.rowX() + layout.rowW(), y + ROW_H - 4, UiTheme.ROW_SELECTED_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, layout.rowX(), y, layout.rowW(), ROW_H - 4, UiTheme.ACCENT);
		renderDragDots(graphics, layout.dragX(), y + 26, 0xFFE5EDF7);
		int previewY = y + (ROW_H - 4 - layout.previewSize()) / 2;
		TemplatePreviewRenderer.renderPreviewBox(graphics, dragging, layout.previewX(), previewY, layout.previewSize());
		String label = dragging.name != null ? dragging.name : "Template";
		if (nameW > 0) {
			graphics.drawString(screen.screenFont(), Component.literal(ellipsize(screen.screenFont(), label, nameW)), layout.nameX(), y + (ROW_H - screen.screenFont().lineHeight) / 2 - 1, UiTheme.TEXT, false);
		}
	}

	private static void renderFooterHint(SettingsScreen screen, GuiGraphics graphics) {
		String hint = "Drag and drop to reorder templates.";
		int actionLeft = screen.panelRight() - FOOTER_INSET - FOOTER_IMPORT_W;
		int maxHintW = Math.max(40, actionLeft - screen.templatesListX - 22);
		Font font = screen.screenFont();
		if (font.width(hint) > maxHintW && maxHintW > font.width("...")) {
			hint = font.plainSubstrByWidth(hint, maxHintW - font.width("...")) + "...";
		}
		graphics.drawString(font, Component.literal(hint), screen.templatesListX + FOOTER_INSET, footerY(screen, PresetLibraryScreen.MY_PRESET_FOOTER_BUTTON_H) - 13, UiTheme.TEXT_MUTED, false);
	}

	private static int footerY(SettingsScreen screen, int footerH) {
		return screen.contentBottom() - FOOTER_INSET - footerH;
	}

	private static int importModalW(SettingsScreen screen) {
		return Math.min(390, Math.max(260, screen.panelWidth() - 88));
	}

	private static int importModalH(SettingsScreen screen) {
		return Math.min(286, Math.max(210, screen.contentBottom() - screen.contentTop - 48));
	}

	private static int importModalX(SettingsScreen screen, int modalW) {
		return screen.panelLeft() + (screen.panelWidth() - modalW) / 2;
	}

	private static int importModalY(SettingsScreen screen, int modalH) {
		return screen.contentTop + Math.max(0, (screen.contentBottom() - screen.contentTop - modalH) / 2);
	}

	private static void renderDragDots(GuiGraphics graphics, int x, int y, int color) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 2; col++) {
				int px = x + col * 8;
				int py = y + row * 8;
				graphics.fill(px, py, px + 4, py + 4, color);
			}
		}
	}

	private static String ellipsize(Font font, String text, int width) {
		String s = text != null ? text : "";
		if (width <= 0) {
			return "";
		}
		String ellipsis = "...";
		if (font.width(s) > width && width > font.width(ellipsis)) {
			return font.plainSubstrByWidth(s, width - font.width(ellipsis)) + ellipsis;
		}
		return font.plainSubstrByWidth(s, width);
	}
}
