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
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);
		int contentX = x + 24;
		int headerY = y + 45;
		g.drawString(font, Component.literal("Choose a built-in preset to use as a starting point."), contentX, headerY, UiTheme.textMuted(), false);
		if (screen.selectedBuiltIn == null && !screen.builtInRows.isEmpty()) {
			screen.selectedBuiltIn = screen.builtInRows.get(0);
		}
		renderCreateFromNameField(g);

		int count = Math.max(1, screen.builtInRows.size());
		int gap = 12;
		int cardTop = screen.createCardTop();
		int detailsH = 58;
		int detailsY = screen.createDetailsY();
		int availableW = modalW - 48;
		int cardW = Math.max(104, Math.min(132, (availableW - gap * (count - 1)) / count));
		int totalW = cardW * count + gap * (count - 1);
		int cardX = x + (modalW - totalW) / 2;
		int cardH = Math.max(110, Math.min(150, detailsY - cardTop - 26));

		for (int i = 0; i < screen.builtInRows.size(); i++) {
			BuiltInPresets.Definition def = screen.builtInRows.get(i);
			int cardXPos = cardX + i * (cardW + gap);
			boolean selected = screen.selectedBuiltIn != null && screen.selectedBuiltIn.builtInId().equals(def.builtInId());
			boolean hovered = mouseX >= cardXPos && mouseX <= cardXPos + cardW && mouseY >= cardTop && mouseY <= cardTop + cardH;
			renderBuiltInPresetCard(g, def, cardXPos, cardTop, cardW, cardH, selected, hovered);
		}
		renderSelectedBuiltInPanel(g, contentX, detailsY, modalW - 48, detailsH);
		int buttonY = y + modalH - 34;
		int createW = 80;
		int cancelW = 80;
		int gapButtons = 8;
		int createX = x + modalW - 24 - createW;
		int cancelX = createX - gapButtons - cancelW;
		renderModalButton(g, cancelX, buttonY, cancelW, 22, "Cancel", false, true, mouseX, mouseY);
		renderModalButton(g, createX, buttonY, createW, 22, "Create", false, true, screen.selectedBuiltIn != null, mouseX, mouseY);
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
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);

		int dropX = x + 18;
		int dropY = y + 46;
		int dropW = modalW - 36;
		int dropH = Math.max(118, modalH - 96);
		boolean dropHovered = mouseX >= dropX && mouseX <= dropX + dropW && mouseY >= dropY && mouseY <= dropY + dropH;
		g.fill(dropX, dropY, dropX + dropW, dropY + dropH, dropHovered ? UiTheme.controlBgHover() : UiTheme.controlBg());
		drawDashedOutline(g, dropX, dropY, dropW, dropH, dropHovered ? UiTheme.controlBorderHover() : UiTheme.controlBorder());

		int iconSize = 34;
		int iconX = x + modalW / 2 - iconSize / 2;
		int iconY = dropY + 24;
		com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.IMPORT_DROP_ICON, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 16, 16, 16, 16, UiTheme.text());
		g.drawCenteredString(font, Component.literal("Drag and drop your .wpreset file here"), x + modalW / 2, iconY + iconSize + 20, UiTheme.text());
		g.drawCenteredString(font, Component.literal("or click the button below to browse"), x + modalW / 2, iconY + iconSize + 38, UiTheme.textMuted());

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
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);
		g.drawString(font, Component.literal("Choose a name for the copied preset."), x + 24, y + 48, UiTheme.textMuted(), false);
		renderDuplicateNameField(g);

		int buttonY = y + modalH - 36;
		int copyW = 82;
		int cancelW = 82;
		int gap = 8;
		int copyX = x + modalW - 24 - copyW;
		int cancelX = copyX - gap - cancelW;
		renderModalButton(g, cancelX, buttonY, cancelW, 24, "Cancel", false, true, mouseX, mouseY);
		renderCopyButton(g, copyX, buttonY, copyW, 24, mouseX, mouseY);
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
	}

	void renderMyPresetsView(GuiGraphics g, int mouseX, int mouseY) {
		renderMyPresetSubtitle(g);

		int rowsTop = screen.myPresetRowsTop();
		int rowsBottom = screen.myPresetRowsBottom();
		if (screen.myRows.isEmpty()) {
			g.drawCenteredString(font, Component.literal("No presets saved"), screen.panelX + screen.panelW / 2, (rowsTop + rowsBottom) / 2, UiTheme.textSubtle());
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
			int bg = hovered ? UiTheme.controlBgStrongHover() : UiTheme.controlBgStrong();
			g.fill(rowX, rowY, rowX + rowW, rowY + PresetLibraryScreen.MY_PRESET_ROW_H - 4, bg);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, rowX, rowY, rowW, PresetLibraryScreen.MY_PRESET_ROW_H - 4, hovered ? UiTheme.controlBorderHover() : UiTheme.controlBorder());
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
					g.drawString(font, Component.literal(label), layout.nameX(), rowY + layout.nameYOffset(PresetLibraryScreen.MY_PRESET_ROW_H, font.lineHeight), preset != null && preset.visibleInLists ? UiTheme.text() : UiTheme.textSubtle(), false);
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
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, UiTheme.controlBorder());
		renderChecker(g, x + 1, y + 1, w - 2, h - 2, 8);
		if (LabelPresetStore.isBlockOnlyPreset(preset)) {
			PresetLibraryBlockPreviewRenderer.render(g, preset, x + 3, y + 3, w - 6, h - 6);
			return;
		}
		if (preset == null || preset.composition == null) return;
		renderPresetPreviewFit(g, preset.composition, preset.globals, preset, x + 5, y + 5, w - 10, h - 10, 50);
	}

	void renderDeletePresetModal(GuiGraphics g, int mouseX, int mouseY) {
		if (screen.deleteModalPreset == null) return;
        var pointer = new UiDropdownPointer(mouseX, mouseY, PresetLibraryDropdownInput.capturesPointer(screen));
        mouseX = pointer.backgroundX(); mouseY = pointer.backgroundY();
		com.wwaypoints.client.compat.GuiCompat.beginOverlay(g);
		int modalW = screen.deleteModalW();
		int modalH = screen.deleteModalH();
		int x = screen.deleteModalX();
		int y = screen.deleteModalY();
		float modalT = smoothAnimationProgress(screen.deleteModalOpenedAtMs, 170L);
		int dimAlpha = (int)(0x22 + 0x66 * modalT);
		int dimX = screen.embeddedMode ? screen.modalViewportX : screen.panelX;
		int dimY = screen.embeddedMode ? screen.modalViewportY : screen.panelY;
		int dimW = screen.embeddedMode ? screen.modalViewportW : screen.panelW;
		int dimH = screen.embeddedMode ? screen.modalViewportH : screen.panelH;
		g.fill(dimX, dimY, dimX + dimW, dimY + dimH, (dimAlpha << 24));
		float scale = 0.94F + 0.06F * modalT;
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(x + modalW / 2.0F, y + modalH / 2.0F);
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		renderModalFrame(g, "Delete Preset", x, y, modalW, modalH, 54);
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);

		String name = screen.deleteModalPreset.name != null && !screen.deleteModalPreset.name.isBlank() ? screen.deleteModalPreset.name : "Preset";
		if (screen.deleteModalShowImpact) {
			g.drawString(font, Component.literal("Are you sure you want to delete " + name + "?"), x + 18, y + 50, UiTheme.text(), false);
		} else {
			g.drawString(font, Component.literal("You have modified this preset."), x + 18, y + 48, UiTheme.text(), false);
			g.drawString(font, Component.literal("Are you sure you want to delete " + name + "?"), x + 18, y + 64, UiTheme.textMuted(), false);
		}

		int labelY = y + 72;
		if (screen.deleteModalShowImpact) {
			int countsX = x + 18;
			int countsY = y + 72;
			int countsW = modalW - 36;
			int countsH = 62;
			g.fill(countsX, countsY, countsX + countsW, countsY + countsH, UiTheme.controlBg());
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, countsX, countsY, countsW, countsH, UiTheme.controlBorder());
			com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.GLOBAL_ICON, countsX + 13, countsY + 12, 0.0F, 0.0F, 16, 16, 16, 16, UiTheme.text());
			com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.DATA_ICON, countsX + 13, countsY + 38, 0.0F, 0.0F, 16, 16, 16, 16, UiTheme.text());
			g.drawString(font, Component.literal("This world: " + formatWaypointCount(screen.deleteModalCounts.currentWorld())), countsX + 40, countsY + 16, UiTheme.textMuted(), false);
			g.drawString(font, Component.literal("Other saves: " + formatWaypointCount(screen.deleteModalCounts.otherWorlds())), countsX + 40, countsY + 42, UiTheme.textMuted(), false);

			labelY = y + 152;
			g.drawString(font, Component.literal("Remap these waypoints to:"), x + 18, labelY, UiTheme.textMuted(), false);
			renderDeleteReplacementDropdown(g, x + 18, labelY + 18, modalW - 36, 46, mouseX, mouseY);
		}

		int buttonY = y + modalH - 42;
		int deleteW = 146;
		int cancelW = 102;
		int gap = 10;
		int deleteX = x + 18;
		int cancelX = x + modalW - 18 - cancelW;
		boolean deleteActive = screen.deleteModalCounts.total() <= 0 || screen.deleteModalReplacement != null;
		renderModalButton(g, deleteX, buttonY, deleteW, 28, "Delete Preset", true, deleteActive, mouseX, mouseY);
		renderModalButton(g, cancelX, buttonY, cancelW, 28, "Cancel", false, true, mouseX, mouseY);
		if (screen.deleteModalShowImpact) {
			renderDeleteReplacementDropdownMenu(g, x + 18, labelY + 18, modalW - 36, 46, pointer.x(), pointer.y());
		}
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
	}

	private float deleteDropdownAnimationProgress() {
		if (screen.deleteModalDropdownOpen) {
			return smoothAnimationProgress(screen.deleteModalDropdownOpenedAtMs, 150L);
		}
		if (screen.deleteModalDropdownClosedAtMs > 0L) {
			return 1.0F - smoothAnimationProgress(screen.deleteModalDropdownClosedAtMs, 130L);
		}
		return 0.0F;
	}

	void renderDeleteReplacementDropdown(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		boolean active = !screen.deleteModalReplacements.isEmpty();
		int bg = active ? UiTheme.controlBg() : UiTheme.controlBgDisabled();
		g.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, active ? UiTheme.controlBorder() : UiTheme.controlBorder());
		if (screen.deleteModalReplacement != null) {
			renderPresetPreviewBox(g, screen.deleteModalReplacement, x + 1, y + 1, h - 2, h - 2);
			String label = LabelPresetStore.displayName(screen.deleteModalReplacement);
			int labelX = x + h + 10;
			int maxW = Math.max(20, w - h - 34);
			if (font.width(label) > maxW && maxW > font.width("...")) {
				label = font.plainSubstrByWidth(label, maxW - font.width("...")) + "...";
			}
			g.drawString(font, Component.literal(label), labelX, y + (h - font.lineHeight) / 2, active ? UiTheme.text() : UiTheme.textSubtle(), false);
		}
		drawDownChevron(g, x + w - 18, y + h / 2 - 2, active ? UiTheme.text() : UiTheme.textSubtle());
		if (!screen.deleteModalDropdownOpen || !active) return;
	}

	void renderDeleteReplacementDropdownMenu(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		boolean active = !screen.deleteModalReplacements.isEmpty();
		float openT = deleteDropdownAnimationProgress();
		if (openT <= 0.01F || !active) return;
		int rowH = 46;
		int maxVisible = Math.min(4, screen.deleteModalReplacements.size());
		int menuY = y + h + 3;
		int menuH = maxVisible * rowH;
		int maxScroll = Math.max(0, screen.deleteModalReplacements.size() * rowH - menuH);
		screen.deleteModalDropdownScroll = UiListViewport.clampPixelScroll(screen.deleteModalDropdownScroll, maxScroll);
		int visibleH = Math.max(1, (int)Math.round(menuH * openT));
		g.fill(x, menuY, x + w, menuY + visibleH, UiTheme.popupPanelBg());
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, menuY, w, visibleH, UiTheme.panelBorder());
		g.enableScissor(x, menuY, x + w, menuY + visibleH);
		int start = Math.max(0, (int)(screen.deleteModalDropdownScroll / rowH));
		int offset = -(int)Math.round(screen.deleteModalDropdownScroll - start * rowH);
		for (int i = start; i < screen.deleteModalReplacements.size(); i++) {
			LabelPreset preset = screen.deleteModalReplacements.get(i);
			int rowY = menuY + offset + (i - start) * rowH;
			if (rowY >= menuY + menuH) break;
			if (rowY + rowH <= menuY) continue;
			boolean hovered = screen.deleteModalDropdownOpen && mouseX >= x && mouseX <= x + w && mouseY >= Math.max(menuY, rowY) && mouseY <= Math.min(menuY + visibleH, rowY + rowH);
			g.fill(x + 1, rowY + 1, x + w - 1, rowY + rowH - 1, hovered ? UiTheme.controlBgHover() : 0x00111111);
			renderPresetPreviewBox(g, preset, x + 1, rowY + 1, rowH - 2, rowH - 2);
			String label = LabelPresetStore.displayName(preset);
			int maxW = Math.max(20, w - rowH - 14);
			if (font.width(label) > maxW && maxW > font.width("...")) {
				label = font.plainSubstrByWidth(label, maxW - font.width("...")) + "...";
			}
			g.drawString(font, Component.literal(label), x + rowH + 10, rowY + (rowH - font.lineHeight) / 2, UiTheme.text(), false);
		}
		if (maxScroll > 0) {
			int trackX = x + w - 5;
			UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(
				menuY,
				menuH,
				menuH,
				screen.deleteModalReplacements.size() * rowH,
				screen.deleteModalDropdownScroll,
				18
			);
			g.fill(trackX, menuY + 2, trackX + 2, menuY + visibleH - 2, 0x50353D48);
			if (thumb != null) {
				g.fill(trackX, thumb.y(), trackX + 2, Math.min(menuY + visibleH, thumb.y() + thumb.height()), 0xB0AEB8C4);
			}
		}
		g.disableScissor();
	}

	private void renderModalFrame(GuiGraphics g, String title, int x, int y, int w, int h, int footerHeight) {
		g.fill(x - 4, y - 4, x + w + 4, y + h + 4, UiTheme.popupPanelShadow());
		g.fill(x, y, x + w, y + h, UiTheme.popupPanelBg());
		g.fill(x, y, x + w, y + 36, UiTheme.popupHeaderBg());
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, UiTheme.panelBorder());
		g.drawString(font, Component.literal(title), x + 24, y + 16, UiTheme.text(), false);
		g.hLine(x + 1, x + w - 2, y + 36, UiTheme.panelBorder());
		g.hLine(x + 18, x + w - 19, y + h - footerHeight, UiTheme.panelBorder());
	}

	private void renderCopyButton(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		g.fill(x, y, x + w, y + h, hovered ? 0x8C3A5A86 : 0x7A2F4A72);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, hovered ? 0x8069B0FF : 0x4069B0FF);
		g.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);
		g.drawCenteredString(font, Component.literal("Copy"), x + w / 2, y + (h - font.lineHeight) / 2 + 1, UiTheme.text());
	}

	void renderModalButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean danger, boolean active, int mouseX, int mouseY) {
		renderModalButton(g, x, y, w, h, label, danger, false, active, mouseX, mouseY);
	}

	private void renderModalButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean danger, boolean primary, boolean active, int mouseX, int mouseY) {
		boolean hovered = active && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = !active ? UiTheme.controlBgDisabled()
			: danger ? (hovered ? 0x60401C1C : 0x40241111)
			: primary ? (hovered ? UiTheme.commandPrimaryBgHover() : UiTheme.commandPrimaryBg())
			: (hovered ? UiTheme.commandBgHover() : UiTheme.commandBg());
		int border = danger ? (active ? 0xFFFF5555 : 0xB0AA3333)
			: primary ? (hovered ? UiTheme.controlBorderStrongHover() : UiTheme.controlBorderStrong())
			: (hovered ? UiTheme.controlBorderHover() : UiTheme.controlBorder());
		int color = danger ? (active ? 0xFFFF6666 : 0xFF7A4D4D) : (active ? UiTheme.text() : UiTheme.textSubtle());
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
		int bg = hovered ? UiTheme.commandPrimaryBgHover() : UiTheme.commandPrimaryBg();
		int border = hovered ? UiTheme.controlBorderHover() : UiTheme.controlBorder();
		g.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, border);
		int iconSize = 16;
		String label = "Open File...";
		int gap = 7;
		int groupW = iconSize + gap + font.width(label);
		int groupX = x + (w - groupW) / 2;
		int iconY = y + (h - iconSize) / 2;
		com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.FOLDER_OPEN_ICON, groupX, iconY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, 0xFFE8EEF6);
		g.drawString(font, Component.literal(label), groupX + iconSize + gap, y + (h - font.lineHeight) / 2 + 1, UiTheme.text(), false);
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

	private void drawModalCloseX(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
		boolean hovered = mouseX >= x - 8 && mouseX <= x + 18 && mouseY >= y - 8 && mouseY <= y + 18;
		if (hovered) g.fill(x - 5, y - 5, x + 17, y + 17, UiTheme.controlBgHover());
		com.wwaypoints.client.compat.GuiCompat.blit(g, SettingsTopControlsFactory.closeIcon(), x - 2, y - 2,
			0.0F, 0.0F, 16, 16, 16, 16, hovered ? UiTheme.text() : UiTheme.textMuted());
	}

	private static void drawDownChevron(GuiGraphics g, int x, int y, int color) {
		g.fill(x, y, x + 10, y + 2, color);
		g.fill(x + 2, y + 2, x + 8, y + 4, color);
		g.fill(x + 4, y + 4, x + 6, y + 6, color);
	}

	private static String formatWaypointCount(int count) {
		return count + " waypoint" + (count == 1 ? "" : "s");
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
		g.drawString(font, Component.literal("Preset name"), fieldX, fieldY - 14, UiTheme.textSubtle(), false);
		String current = screen.createNameBox != null ? screen.createNameBox.getValue() : screen.presetNameDraft;
		String count = (current != null ? current.length() : 0) + "/32";
		g.drawString(font, Component.literal(count), fieldX + fieldW + 8, fieldY + 6, UiTheme.textMuted(), false);
		if (screen.validationError != null && !screen.validationError.isBlank()) {
			g.drawString(font, Component.literal(screen.validationError), fieldX, fieldY + PresetLibraryScreen.NAME_FIELD_H + 6, 0xFFFF8A8A, false);
		}
	}

	void renderDuplicateNameField(GuiGraphics g) {
		int fieldW = screen.duplicateNameFieldW();
		int fieldX = screen.duplicateNameFieldX(fieldW);
		int fieldY = screen.duplicateNameFieldY();
		g.drawString(font, Component.literal("Preset name"), fieldX, fieldY - 14, UiTheme.textSubtle(), false);
		String current = screen.duplicateNameBox != null ? screen.duplicateNameBox.getValue() : screen.duplicateNameDraft;
		String count = (current != null ? current.length() : 0) + "/32";
		g.drawString(font, Component.literal(count), fieldX + fieldW + 8, fieldY + 6, UiTheme.textMuted(), false);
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
		int bg = selected ? UiTheme.controlBgStrongPressed() : (hovered ? UiTheme.controlBgStrongHover() : UiTheme.controlBgStrong());
		int border = selected ? UiTheme.controlBorderStrongHover() : (hovered ? UiTheme.controlBorderHover() : UiTheme.controlBorder());
		g.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, border);
		int previewH = Math.max(58, h - 44);
		renderChecker(g, x + 1, y + 1, w - 2, previewH, 8);
		renderBuiltInPresetPreview(g, def, x + 8, y + 10, w - 16, Math.max(34, previewH - 14));
		String label = def != null ? def.displayName() : "";
		int maxLabelW = Math.max(20, w - 14);
		if (font.width(label) > maxLabelW && maxLabelW > font.width("...")) {
			label = font.plainSubstrByWidth(label, maxLabelW - font.width("...")) + "...";
		}
		g.drawCenteredString(font, Component.literal(label), x + w / 2, y + h - 22, selected ? UiTheme.text() : UiTheme.textMuted());
	}

	void renderSelectedBuiltInPanel(GuiGraphics g, int x, int y, int w, int h) {
		BuiltInPresets.Definition def = screen.selectedBuiltIn;
		g.fill(x, y, x + w, y + h, UiTheme.controlBg());
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, UiTheme.controlBorder());
		int iconX = x + 24;
		int iconY = y + 21;
		com.wwaypoints.client.compat.GuiCompat.blit(g, PresetLibraryScreen.GLOBAL_ICON, iconX, iconY,
			0.0F, 0.0F, 16, 16, 16, 16, UiTheme.text());
		String title = def != null ? def.displayName() : "Select a preset";
		int textX = x + 52;
		g.drawString(font, Component.literal(title), textX, y + 13, UiTheme.text(), false);
		g.drawString(font, Component.literal(descriptionForBuiltIn(def)), textX, y + 33, UiTheme.textMuted(), false);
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
		g.drawString(font, Component.literal("Manage, reorder, and share your waypoint presets."), contentX, subtitleY, UiTheme.textMuted(), false);
	}

	void renderMyPresetFooterHint(GuiGraphics g) {
		if (screen.hasActiveStatus()) return;
		int contentX = screen.libraryTextX();
		String hint = "Drag and drop to reorder presets.";
		int maxHintW = Math.max(40, screen.panelW - PresetLibraryScreen.PAD * 2 - 16);
		if (font.width(hint) > maxHintW && maxHintW > font.width("...")) {
			hint = font.plainSubstrByWidth(hint, maxHintW - font.width("...")) + "...";
		}
		g.drawString(font, Component.literal(hint), contentX, screen.myPresetFooterTextY(), UiTheme.textMuted(), false);
	}

	void renderMyPresetReservedZoneCovers(GuiGraphics g) {
		// Reserved zones mask rows outside the viewport; this cover must be opaque.
		int fill = UiTheme.popupPanelBg() | 0xFF000000;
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
