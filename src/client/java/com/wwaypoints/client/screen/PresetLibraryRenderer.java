package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.render.LabelCompositionRenderer;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class PresetLibraryRenderer {
	private final PresetLibraryScreen screen;
	private final Font font;

	PresetLibraryRenderer(PresetLibraryScreen screen) {
		this.screen = screen;
		this.font = screen.uiFont();
	}
	void renderCreateFromView(GuiGraphics g, int mouseX, int mouseY) {
		if (!screen.createModalOpen) return;
		com.wwaypoints.client.compat.GuiCompat.beginOverlay(g);
		int modalW = screen.createModalW();
		int modalH = screen.createModalH();
		int x = screen.createModalX();
		int y = screen.createModalY();
		float modalT = smoothAnimationProgress(screen.createModalOpenedAtMs, 170L);
		int dimAlpha = (int)(0x18 + 0x68 * modalT);
		int dimX = screen.embeddedMode ? screen.modalViewportX : screen.panelX;
		int dimY = screen.embeddedMode ? screen.modalViewportY : screen.panelY;
		int dimW = screen.embeddedMode ? screen.modalViewportW : screen.panelW;
		int dimH = screen.embeddedMode ? screen.modalViewportH : screen.panelH;
		g.fill(dimX, dimY, dimX + dimW, dimY + dimH, (dimAlpha << 24));
		float scale = 0.96F + 0.04F * modalT;
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(x + modalW / 2.0F, y + modalH / 2.0F);
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		renderModalFrame(g, "Create From", x, y, modalW, modalH, 44);
		int contentX = x + 24;
		int headerY = y + 45;
		g.drawString(font, Component.literal("Choose a built-in preset to use as a starting point."), contentX, headerY, UiTheme.TEXT_MUTED, false);
		if (screen.selectedBuiltIn == null && !screen.builtInRows.isEmpty()) {
			screen.selectedBuiltIn = screen.builtInRows.get(0);
		}
		renderCreateFromNameField(g);

		var cards = screen.createCards();
		int detailsH = screen.compactCreateModal() ? 46 : 58;
		int detailsY = screen.createDetailsY();

		for (int i = 0; i < screen.builtInRows.size(); i++) {
			BuiltInPresets.Definition def = screen.builtInRows.get(i);
			boolean selected = screen.selectedBuiltIn != null && screen.selectedBuiltIn.builtInId().equals(def.builtInId());
			renderBuiltInPresetCard(g, def, cards.x(i), cards.y(), cards.width(), cards.height(),
				selected, cards.contains(i, mouseX, mouseY));
			if (screen.nameDialogs.cardFocused(i)) {
				UiRenderUtil.renderCleanOutline(g, cards.x(i), cards.y(), cards.width(), cards.height(), UiTheme.ACCENT);
			}
		}
		renderSelectedBuiltInPanel(g, contentX, detailsY, modalW - 48, detailsH);
		screen.nameDialogs.renderActions(g, mouseX, mouseY);
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
	}

	void renderImportModal(GuiGraphics g, int mouseX, int mouseY) {
		if (!screen.importModalOpen) return;
		com.wwaypoints.client.compat.GuiCompat.beginOverlay(g);
		int modalW = screen.importModalW();
		int modalH = screen.importModalH();
		int x = screen.importModalX();
		int y = screen.importModalY();
		float modalT = smoothAnimationProgress(screen.importModalOpenedAtMs, 170L);
		int dimAlpha = (int)(0x18 + 0x68 * modalT);
		int dimX = screen.embeddedMode ? screen.modalViewportX : screen.panelX;
		int dimY = screen.embeddedMode ? screen.modalViewportY : screen.panelY;
		int dimW = screen.embeddedMode ? screen.modalViewportW : screen.panelW;
		int dimH = screen.embeddedMode ? screen.modalViewportH : screen.panelH;
		g.fill(dimX, dimY, dimX + dimW, dimY + dimH, (dimAlpha << 24));
		float scale = 0.96F + 0.04F * modalT;
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(x + modalW / 2.0F, y + modalH / 2.0F);
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		renderModalFrame(g, "Import Preset", x, y, modalW, modalH, 44);
		UiDialogClose.render(g, x + modalW, y, PresetLibraryScreenState.MODAL_HEADER_HEIGHT, mouseX, mouseY);

		int dropX = x + 18;
		int dropY = y + 46;
		int dropW = modalW - 36;
		int dropH = Math.max(118, modalH - 96);
		boolean dropHovered = mouseX >= dropX && mouseX <= dropX + dropW && mouseY >= dropY && mouseY <= dropY + dropH;
		g.fill(dropX, dropY, dropX + dropW, dropY + dropH, dropHovered ? UiTheme.CONTROL_BG_HOVER : UiTheme.CONTROL_BG);
		drawDashedOutline(g, dropX, dropY, dropW, dropH, dropHovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);

		int iconSize = 34;
		int iconX = x + modalW / 2 - iconSize / 2;
		int iconY = dropY + 24;
		com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.IMPORT_DROP_ICON, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 16, 16, 16, 16, UiTheme.TEXT);
		g.drawCenteredString(font, Component.literal("Drag and drop your .wpreset file here"), x + modalW / 2, iconY + iconSize + 20, UiTheme.TEXT);
		g.drawCenteredString(font, Component.literal("or click the button below to browse"), x + modalW / 2, iconY + iconSize + 38, UiTheme.TEXT_MUTED);

		int openW = 118;
		int openH = 22;
		int openX = x + modalW / 2 - openW / 2;
		int openY = dropY + dropH - openH - 22;
		renderImportOpenButton(g, openX, openY, openW, openH, mouseX, mouseY);

		int cancelW = 82;
		int cancelH = 24;
		int cancelX = x + modalW - 18 - cancelW;
		int cancelY = y + modalH - 34;
		renderModalButton(g, cancelX, cancelY, cancelW, cancelH, "Cancel", false, true, mouseX, mouseY);
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
	}

	void renderDuplicatePresetModal(GuiGraphics g, int mouseX, int mouseY) {
		if (screen.duplicateModalPreset == null) return;
		com.wwaypoints.client.compat.GuiCompat.beginOverlay(g);
		int modalW = screen.duplicateModalW();
		int modalH = screen.duplicateModalH();
		int x = screen.duplicateModalX();
		int y = screen.duplicateModalY();
		float modalT = smoothAnimationProgress(screen.duplicateModalOpenedAtMs, 170L);
		int dimAlpha = (int)(0x20 + 0x62 * modalT);
		int dimX = screen.embeddedMode ? screen.modalViewportX : screen.panelX;
		int dimY = screen.embeddedMode ? screen.modalViewportY : screen.panelY;
		int dimW = screen.embeddedMode ? screen.modalViewportW : screen.panelW;
		int dimH = screen.embeddedMode ? screen.modalViewportH : screen.panelH;
		g.fill(dimX, dimY, dimX + dimW, dimY + dimH, (dimAlpha << 24));
		float scale = 0.96F + 0.04F * modalT;
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(x + modalW / 2.0F, y + modalH / 2.0F);
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		renderModalFrame(g, "Name Copied Preset", x, y, modalW, modalH, 44);
		g.drawString(font, Component.literal("Choose a name for the copied preset."), x + 24, y + 48, UiTheme.TEXT_MUTED, false);
		renderDuplicateNameField(g);

		screen.nameDialogs.renderActions(g, mouseX, mouseY);
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
	}

	void renderMyPresetsView(GuiGraphics g, int mouseX, int mouseY) {
		renderMyPresetSubtitle(g);

		int rowsTop = screen.myPresetRowsTop();
		int rowsBottom = screen.myPresetRowsBottom();
		if (screen.myRows.isEmpty()) {
			g.drawCenteredString(font, Component.literal("No presets saved"), screen.panelX + screen.panelW / 2, (rowsTop + rowsBottom) / 2, UiTheme.TEXT_SUBTLE);
			return;
		}
		MyPresetRowLayout layout = screen.myPresetRowLayout();
		int rowX = layout.rowX();
		int rowW = layout.rowW();
		int nameMaxW = Math.max(0, layout.nameRight() - layout.nameX());
		g.enableScissor(rowX, rowsTop, rowX + rowW + 8, rowsBottom);
		for (int i = 0; i < screen.myRows.size(); i++) {
			LabelPreset preset = screen.myRows.get(i);
			int visualIndex = screen.visualMyPresetIndex(i, preset);
			int targetY = screen.myPresetRowTop(visualIndex);
			boolean dragging = preset != null && preset.id != null && preset.id.equals(screen.draggingPresetId) && screen.dragMoved;
			if (dragging) continue;
			int rowY = (int)Math.round(screen.animatedMyPresetRowY(preset, targetY));
			if (rowY + PresetLibraryScreen.MY_PRESET_ROW_H < rowsTop || rowY > rowsBottom) continue;
			boolean hovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowY && mouseY <= rowY + PresetLibraryScreen.MY_PRESET_ROW_H;
			int bg = hovered ? UiTheme.CONTROL_BG_STRONG_HOVER : UiTheme.CONTROL_BG_STRONG;
			g.fill(rowX, rowY, rowX + rowW, rowY + PresetLibraryScreen.MY_PRESET_ROW_H - 4, bg);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, rowX, rowY, rowW, PresetLibraryScreen.MY_PRESET_ROW_H - 4, hovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);
			if (preset != null && !preset.visibleInLists) {
				g.fill(rowX + 1, rowY + 1, rowX + rowW - 1, rowY + PresetLibraryScreen.MY_PRESET_ROW_H - 5, 0x26000000);
			}
			if (!LabelPresetStore.isBlockOnlyPreset(preset)) {
				renderDragDots(g, layout.dragX(), rowY + 26, preset != null && preset.visibleInLists ? 0xFF7F8994 : 0xFF4E5660);
			}
			int previewY = rowY + (PresetLibraryScreen.MY_PRESET_ROW_H - 4 - layout.previewSize()) / 2;
			renderPresetPreviewBox(g, preset, layout.previewX(), previewY, layout.previewSize(), layout.previewSize());
			if (!dragging && (preset == null || preset.id == null || !preset.id.equals(screen.editingPresetId))) {
				String label = LabelPresetStore.displayNameWithState(preset);
				if (font.width(label) > nameMaxW && nameMaxW > font.width("...")) {
					label = font.plainSubstrByWidth(label, nameMaxW - font.width("...")) + "...";
				}
				if (nameMaxW > 0) {
					g.drawString(font, Component.literal(label), layout.nameX(), rowY + layout.nameYOffset(PresetLibraryScreen.MY_PRESET_ROW_H, font.lineHeight), preset != null && preset.visibleInLists ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);
				}
			}
		}
		screen.renderMyPresetDragPreview(g, mouseY, nameMaxW);
		g.disableScissor();
		screen.renderMyPresetScrollbar(g, rowsTop, rowsBottom);
		renderMyPresetFooterHint(g);
	}

	void renderPresetPreviewBox(GuiGraphics g, LabelPreset preset, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, 0x3813171B);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, UiTheme.CONTROL_BORDER);
		renderChecker(g, x + 1, y + 1, w - 2, h - 2, 8);
		if (LabelPresetStore.isBlockOnlyPreset(preset)) {
			PresetLibraryBlockPreviewRenderer.render(g, preset, x + 3, y + 3, w - 6, h - 6);
			return;
		}
		if (preset == null || preset.composition == null) return;
		renderPresetPreviewFit(g, preset.composition, preset.globals, preset, x + 5, y + 5, w - 10, h - 10, 50);
	}

	private void renderModalFrame(GuiGraphics g, String title, int x, int y, int w, int h, int footerHeight) {
		g.fill(x - 4, y - 4, x + w + 4, y + h + 4, UiTheme.POPUP_PANEL_SHADOW);
		g.fill(x, y, x + w, y + h, UiTheme.POPUP_PANEL_BG);
		g.fill(x, y, x + w, y + PresetLibraryScreenState.MODAL_HEADER_HEIGHT, UiTheme.POPUP_HEADER_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, UiTheme.PANEL_BORDER);
		g.drawString(font, Component.literal(title), x + 24, UiRenderUtil.centeredTextY(y, PresetLibraryScreenState.MODAL_HEADER_HEIGHT, font.lineHeight), UiTheme.TEXT, false);
		g.hLine(x + 1, x + w - 2, y + PresetLibraryScreenState.MODAL_HEADER_HEIGHT, UiTheme.PANEL_BORDER);
		g.hLine(x + 18, x + w - 19, y + h - footerHeight, UiTheme.PANEL_BORDER);
	}

	void renderModalButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean danger, boolean active, int mouseX, int mouseY) {
		renderModalButton(g, x, y, w, h, label, danger, false, active, mouseX, mouseY);
	}

	private void renderModalButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean danger, boolean primary, boolean active, int mouseX, int mouseY) {
		boolean hovered = active && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = !active ? UiTheme.CONTROL_BG_DISABLED
			: danger ? (hovered ? 0x60401C1C : 0x40241111)
			: primary ? (hovered ? UiTheme.COMMAND_PRIMARY_BG_HOVER : UiTheme.COMMAND_PRIMARY_BG)
			: (hovered ? UiTheme.COMMAND_BG_HOVER : UiTheme.COMMAND_BG);
		int border = danger ? (active ? 0xFFFF5555 : 0xB0AA3333)
			: primary ? (hovered ? UiTheme.CONTROL_BORDER_STRONG_HOVER : UiTheme.CONTROL_BORDER_STRONG)
			: (hovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);
		int color = danger ? (active ? 0xFFFF6666 : 0xFF7A4D4D) : (active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE);
		g.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, border);
		if (danger) {
			int iconSize = 16;
			int gap = 8;
			int groupW = iconSize + gap + font.width(label);
			int groupX = x + (w - groupW) / 2;
			com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.DELETE_ICON, groupX, y + (h - iconSize) / 2, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, color);
			g.drawString(font, Component.literal(label), groupX + iconSize + gap, y + (h - font.lineHeight) / 2 + 1, color, false);
		} else {
			g.drawCenteredString(font, Component.literal(label), x + w / 2, y + (h - font.lineHeight) / 2 + 1, color);
		}
	}

	void renderImportOpenButton(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = hovered ? UiTheme.COMMAND_PRIMARY_BG_HOVER : UiTheme.COMMAND_PRIMARY_BG;
		int border = hovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER;
		g.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, border);
		int iconSize = 16;
		String label = "Open File...";
		int gap = 7;
		int groupW = iconSize + gap + font.width(label);
		int groupX = x + (w - groupW) / 2;
		int iconY = y + (h - iconSize) / 2;
		com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.FOLDER_OPEN_ICON, groupX, iconY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, 0xFFE8EEF6);
		g.drawString(font, Component.literal(label), groupX + iconSize + gap, y + (h - font.lineHeight) / 2 + 1, UiTheme.TEXT, false);
	}

	private static void drawDashedOutline(GuiGraphics g, int x, int y, int w, int h, int color) {
		int dash = 5;
		int gap = 4;
		for (int px = x; px < x + w; px += dash + gap) {
			g.fill(px, y, Math.min(px + dash, x + w), y + 1, color);
			g.fill(px, y + h - 1, Math.min(px + dash, x + w), y + h, color);
		}
		for (int py = y; py < y + h; py += dash + gap) {
			g.fill(x, py, x + 1, Math.min(py + dash, y + h), color);
			g.fill(x + w - 1, py, x + w, Math.min(py + dash, y + h), color);
		}
	}

	static float smoothAnimationProgress(long startedAtMs, long durationMs) {
		if (!UiAnimations.enabled()) return 1.0F;
		if (startedAtMs <= 0L || durationMs <= 0L) return 1.0F;
		float t = (System.currentTimeMillis() - startedAtMs) / (float)durationMs;
		t = Mth.clamp(t, 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}

	void renderDragDots(GuiGraphics g, int x, int y, int color) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 2; col++) {
				int px = x + col * 8;
				int py = y + row * 8;
				g.fill(px, py, px + 4, py + 4, color);
			}
		}
	}

	void renderCreateFromNameField(GuiGraphics g) {
		int fieldW = screen.createNameFieldW();
		int fieldX = screen.createNameFieldX(fieldW);
		int fieldY = screen.createNameFieldY();
		g.drawString(font, Component.literal("Preset name"), fieldX, fieldY - 14, UiTheme.TEXT_SUBTLE, false);
		String current = screen.createNameBox != null ? screen.createNameBox.getValue() : screen.presetNameDraft;
		String count = (current != null ? current.length() : 0) + "/32";
		g.drawString(font, Component.literal(count), fieldX + fieldW + 8, fieldY + 6, UiTheme.TEXT_MUTED, false);
		if (screen.validationError != null && !screen.validationError.isBlank()) {
			g.drawString(font, Component.literal(screen.validationError), fieldX, fieldY + PresetLibraryScreen.NAME_FIELD_H + 6, 0xFFFF8A8A, false);
		}
	}

	void renderDuplicateNameField(GuiGraphics g) {
		int fieldW = screen.duplicateNameFieldW();
		int fieldX = screen.duplicateNameFieldX(fieldW);
		int fieldY = screen.duplicateNameFieldY();
		g.drawString(font, Component.literal("Preset name"), fieldX, fieldY - 14, UiTheme.TEXT_SUBTLE, false);
		String current = screen.duplicateNameBox != null ? screen.duplicateNameBox.getValue() : screen.duplicateNameDraft;
		String count = (current != null ? current.length() : 0) + "/32";
		g.drawString(font, Component.literal(count), fieldX + fieldW + 8, fieldY + 6, UiTheme.TEXT_MUTED, false);
		if (screen.duplicateValidationError != null && !screen.duplicateValidationError.isBlank()) {
			g.drawString(font, Component.literal(screen.duplicateValidationError), fieldX, fieldY + PresetLibraryScreen.NAME_FIELD_H + 6, 0xFFFF8A8A, false);
		}
	}

	void renderBuiltInPresetCard(
		GuiGraphics g,
		BuiltInPresets.Definition def,
		int x,
		int y,
		int w,
		int h,
		boolean selected,
		boolean hovered
	) {
		int bg = selected ? UiTheme.CONTROL_BG_STRONG_PRESSED : (hovered ? UiTheme.CONTROL_BG_STRONG_HOVER : UiTheme.CONTROL_BG_STRONG);
		int border = selected ? UiTheme.CONTROL_BORDER_STRONG_HOVER : (hovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);
		g.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, border);
		int labelHeight = Math.min(28, h);
		int previewH = Math.max(0, h - labelHeight - 2);
		if (previewH > 0) renderChecker(g, x + 1, y + 1, w - 2, previewH, 8);
		if (w > 16 && previewH > 14) renderBuiltInPresetPreview(g, def, x + 8, y + 8, w - 16, previewH - 14);
		String label = def != null ? def.displayName() : "";
		int maxLabelW = Math.max(20, w - 14);
		if (font.width(label) > maxLabelW && maxLabelW > font.width("...")) {
			label = font.plainSubstrByWidth(label, maxLabelW - font.width("...")) + "...";
		}
		g.drawCenteredString(font, Component.literal(label), x + w / 2,
			UiRenderUtil.centeredTextY(y + h - labelHeight - 1, labelHeight, font.lineHeight), selected ? UiTheme.TEXT : UiTheme.TEXT_MUTED);
	}

	void renderSelectedBuiltInPanel(GuiGraphics g, int x, int y, int w, int h) {
		BuiltInPresets.Definition def = screen.selectedBuiltIn;
		g.fill(x, y, x + w, y + h, UiTheme.CONTROL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, UiTheme.CONTROL_BORDER);
		int iconX = x + 24;
		int iconY = y + (h - 16) / 2;
		com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.GLOBAL_ICON, iconX, iconY,
			0.0F, 0.0F, 16, 16, 16, 16, UiTheme.TEXT);
		String title = def != null ? def.displayName() : "Select a preset";
		int textX = x + 52;
		int titleY = UiRenderUtil.centeredTextY(y, h, font.lineHeight + 17);
		g.drawString(font, Component.literal(title), textX, titleY, UiTheme.TEXT, false);
		g.drawString(font, UiRenderUtil.ellipsize(font, descriptionForBuiltIn(def), w - 64),
			textX, titleY + 17, UiTheme.TEXT_MUTED, false);
	}

	void renderBuiltInPresetPreview(GuiGraphics g, BuiltInPresets.Definition def, int x, int y, int w, int h) {
		if (def == null) return;
		LabelComposition comp = def.factory().get();
		LabelGlobals globals = def.globalsFactory().get();
		renderPresetPreviewFit(g, comp, globals, null, x, y, w, h, 50);
	}

	void renderPresetPreviewFit(
		GuiGraphics g,
		LabelComposition comp,
		LabelGlobals globals,
		LabelPreset preset,
		int x,
		int y,
		int w,
		int h,
		int distanceBlocks
	) {
        LabelPresetPreviewRenderer.render(g, comp, globals, preset, screen.createPreviewWaypoint, x, y, w, h, distanceBlocks);
	}


	private static void renderChecker(GuiGraphics g, int x, int y, int w, int h, int tile) {
		if (w <= 0 || h <= 0) return;
		int t = Math.max(4, tile);
		for (int yy = y; yy < y + h; yy += t) {
			for (int xx = x; xx < x + w; xx += t) {
				boolean alt = ((xx - x) / t + (yy - y) / t & 1) == 0;
				g.fill(xx, yy, Math.min(x + w, xx + t), Math.min(y + h, yy + t), alt ? 0x38363F47 : 0x302C343C);
			}
		}
	}


	private static String descriptionForBuiltIn(BuiltInPresets.Definition def) {
		if (def == null) return "Choose a built-in preset to continue.";
		return switch (def.builtInId()) {
			case "builtin.icon" -> "Displays an icon above the distance label.";
			case "builtin.text" -> "Displays waypoint text above the distance label.";
			case "builtin.icon_colored" -> "Displays a colored icon above the distance label.";
			case "builtin.text_colored" -> "Displays colored waypoint text above the distance label.";
			case "builtin.simple" -> "Displays a compact simple marker style.";
			default -> "Uses this built-in preset as a starting point.";
		};
	}

	String titleText() {
		return "Waypoint Presets";
	}

	void renderStatus(GuiGraphics g) {
		if (!screen.hasActiveStatus()) {
			return;
		}
		int x = screen.panelX + PresetLibraryScreen.PAD;
		int y = screen.myPresetFooterTextY();
		int maxW = Math.max(40, screen.panelW - PresetLibraryScreen.PAD * 2 - 292);
		String s = screen.statusMessage;
		if (font.width(s) > maxW && maxW > font.width("...")) {
			s = font.plainSubstrByWidth(s, maxW - font.width("...")) + "...";
		}
		g.drawString(font, Component.literal(s), x, y, screen.statusColor, false);
	}

	void renderMyPresetSubtitle(GuiGraphics g) {
		int contentX = screen.libraryTextX();
		int subtitleY = screen.panelY + (screen.embeddedMode ? 10 : PresetLibraryScreen.HEADER_H + 18);
		g.drawString(font, Component.literal("Manage, reorder, and share your waypoint presets."), contentX, subtitleY, UiTheme.TEXT_MUTED, false);
	}

	void renderMyPresetFooterHint(GuiGraphics g) {
		if (screen.hasActiveStatus()) return;
		int contentX = screen.libraryTextX();
		String hint = "Drag and drop to reorder presets.";
		int maxHintW = Math.max(40, screen.panelW - PresetLibraryScreen.PAD * 2 - 16);
		if (font.width(hint) > maxHintW && maxHintW > font.width("...")) {
			hint = font.plainSubstrByWidth(hint, maxHintW - font.width("...")) + "...";
		}
		g.drawString(font, Component.literal(hint), contentX, screen.myPresetFooterTextY(), UiTheme.TEXT_MUTED, false);
	}

	void renderMyPresetReservedZoneCovers(GuiGraphics g) {
		// Reserved zones mask rows outside the viewport; this cover must be opaque.
		int fill = UiTheme.POPUP_PANEL_BG | 0xFF000000;
		int left = screen.panelX + 1;
		int right = screen.panelX + screen.panelW - 1;
		g.fill(left, screen.panelY + (screen.embeddedMode ? 0 : PresetLibraryScreen.HEADER_H), right, screen.myPresetRowsTop(), fill);
		g.fill(left, screen.myPresetRowsBottom(), right, screen.panelY + screen.panelH - 1, fill);
		renderMyPresetSubtitle(g);
		if (screen.hasActiveStatus()) {
			renderStatus(g);
		} else {
			renderMyPresetFooterHint(g);
		}
	}

}
