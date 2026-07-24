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
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class PresetLibraryRenderer {
	private static final int BLOCK_ONLY_PREVIEW_RGB = 0x4CAEFF;

	private final PresetLibraryScreen screen;
	private final Font font;

	PresetLibraryRenderer(PresetLibraryScreen screen) {
		this.screen = screen;
		this.font = screen.uiFont();
	}
	void renderCreateFromView(GuiGraphics g, int mouseX, int mouseY) {
		if (!screen.createModalOpen) return;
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
		g.pose().pushMatrix();
		g.pose().translate(x + modalW / 2.0F, y + modalH / 2.0F);
		g.pose().scale(scale, scale);
		g.pose().translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		g.fill(x - 3, y - 3, x + modalW + 3, y + modalH + 3, 0x70353D48);
		g.fill(x, y, x + modalW, y + modalH, 0xF011161C);
		g.renderOutline(x, y, modalW, modalH, 0x90606A75);

		g.drawCenteredString(font, Component.literal("Create From"), x + modalW / 2, y + 14, UiTheme.TEXT);
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);
		int contentX = x + 24;
		int headerY = y + 45;
		g.drawString(font, Component.literal("Choose a built-in preset to use as a starting point."), contentX, headerY, UiTheme.TEXT_MUTED, false);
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
		renderModalButton(g, cancelX, buttonY, cancelW, 22, "Cancel", false, false, true, mouseX, mouseY);
		renderModalButton(g, createX, buttonY, createW, 22, "Create", false, true, screen.selectedBuiltIn != null, mouseX, mouseY);
		g.pose().popMatrix();
	}

	void renderImportModal(GuiGraphics g, int mouseX, int mouseY) {
		if (!screen.importModalOpen) return;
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
		g.pose().pushMatrix();
		g.pose().translate(x + modalW / 2.0F, y + modalH / 2.0F);
		g.pose().scale(scale, scale);
		g.pose().translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		g.fill(x - 3, y - 3, x + modalW + 3, y + modalH + 3, 0x70353D48);
		g.fill(x, y, x + modalW, y + modalH, 0xF011161C);
		g.renderOutline(x, y, modalW, modalH, 0x90606A75);

		g.drawCenteredString(font, Component.literal("Import Preset"), x + modalW / 2, y + 16, UiTheme.TEXT);
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);

		int dropX = x + 18;
		int dropY = y + 46;
		int dropW = modalW - 36;
		int dropH = Math.max(118, modalH - 96);
		boolean dropHovered = mouseX >= dropX && mouseX <= dropX + dropW && mouseY >= dropY && mouseY <= dropY + dropH;
		g.fill(dropX, dropY, dropX + dropW, dropY + dropH, dropHovered ? 0x321F4D8D : 0x2A111820);
		drawDashedOutline(g, dropX, dropY, dropW, dropH, dropHovered ? UiTheme.ACCENT : 0x907A8490);

		int iconSize = 34;
		int iconX = x + modalW / 2 - iconSize / 2;
		int iconY = dropY + 24;
		g.blit(RenderPipelines.GUI_TEXTURED, PresetLibraryScreen.IMPORT_DROP_ICON, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 16, 16, 16, 16, UiTheme.TEXT);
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
		renderModalButton(g, cancelX, cancelY, cancelW, cancelH, "Cancel", false, false, true, mouseX, mouseY);
		g.pose().popMatrix();
	}

	void renderDuplicatePresetModal(GuiGraphics g, int mouseX, int mouseY) {
		if (screen.duplicateModalPreset == null) return;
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
		g.pose().pushMatrix();
		g.pose().translate(x + modalW / 2.0F, y + modalH / 2.0F);
		g.pose().scale(scale, scale);
		g.pose().translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		g.fill(x - 3, y - 3, x + modalW + 3, y + modalH + 3, 0x70353D48);
		g.fill(x, y, x + modalW, y + modalH, 0xF011161C);
		g.renderOutline(x, y, modalW, modalH, 0x90606A75);

		g.drawCenteredString(font, Component.literal("Name Copied Preset"), x + modalW / 2, y + 16, UiTheme.TEXT);
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);
		g.drawString(font, Component.literal("Choose a name for the copied preset."), x + 24, y + 48, UiTheme.TEXT_MUTED, false);
		renderDuplicateNameField(g);

		int buttonY = y + modalH - 36;
		int copyW = 82;
		int cancelW = 82;
		int gap = 8;
		int copyX = x + modalW - 24 - copyW;
		int cancelX = copyX - gap - cancelW;
		renderModalButton(g, cancelX, buttonY, cancelW, 24, "Cancel", false, false, true, mouseX, mouseY);
		renderModalButton(g, copyX, buttonY, copyW, 24, "Copy", false, true, true, mouseX, mouseY);
		g.pose().popMatrix();
	}

	void renderMyPresetsView(GuiGraphics g, int mouseX, int mouseY) {
		int contentX = screen.panelX + PresetLibraryScreen.PAD + 8;
		int subtitleY = screen.panelY + PresetLibraryScreen.HEADER_H + 18;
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
		screen.pruneMyPresetAnimations();
		g.enableScissor(rowX, rowsTop, rowX + rowW + 8, rowsBottom);
		for (int i = 0; i < screen.myRows.size(); i++) {
			LabelPreset preset = screen.myRows.get(i);
			int visualIndex = screen.visualMyPresetIndex(i, preset);
			int targetY = screen.myPresetRowTop(visualIndex);
			if (targetY + PresetLibraryScreen.MY_PRESET_ROW_H < rowsTop || targetY > rowsBottom) continue;
			boolean dragging = preset != null && preset.id != null && preset.id.equals(screen.draggingPresetId) && screen.dragMoved;
			if (dragging) continue;
			int rowY = (int)Math.round(screen.animatedMyPresetRowY(preset, targetY));
			boolean hovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowY && mouseY <= rowY + PresetLibraryScreen.MY_PRESET_ROW_H;
			int bg = hovered ? 0x4A202831 : 0x3813171B;
			g.fill(rowX, rowY, rowX + rowW, rowY + PresetLibraryScreen.MY_PRESET_ROW_H - 4, bg);
			g.renderOutline(rowX, rowY, rowW, PresetLibraryScreen.MY_PRESET_ROW_H - 4, hovered ? UiTheme.CONTROL_BORDER_HOVER : 0x604F5964);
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
					g.drawString(font, Component.literal(label), layout.nameX(), rowY + (PresetLibraryScreen.MY_PRESET_ROW_H - font.lineHeight) / 2 - 1, preset != null && preset.visibleInLists ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);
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
		g.renderOutline(x, y, w, h, 0x604F5964);
		renderChecker(g, x + 1, y + 1, w - 2, h - 2, 8);
		if (LabelPresetStore.isBlockOnlyPreset(preset)) {
			renderBlockOnlyPreview(g, preset, x + 3, y + 3, w - 6, h - 6);
			return;
		}
		if (preset == null || preset.composition == null) return;
		renderPresetPreviewFit(g, preset.composition, preset.globals, preset, x + 5, y + 5, w - 10, h - 10, 50);
	}

	private void renderBlockOnlyPreview(GuiGraphics g, LabelPreset preset, int x, int y, int w, int h) {
		int fillPct = preset != null && preset.fillOpacityPercent >= 0
			? preset.fillOpacityPercent
			: WaypointsClient.getConfig().fillOpacityPercent;
		int outlinePct = preset != null && preset.outlineOpacityPercent >= 0
			? preset.outlineOpacityPercent
			: WaypointsClient.getConfig().outlineOpacityPercent;
		int fillAlpha = Mth.clamp(Math.round(fillPct * 255 / 100.0F), 0, 255);
		int outlineAlpha = Mth.clamp(Math.round(outlinePct * 255 / 100.0F), 0, 255);
		int outline = (outlineAlpha << 24) | BLOCK_ONLY_PREVIEW_RGB;
		int fill = (Math.min(fillAlpha, 70) << 24) | BLOCK_ONLY_PREVIEW_RGB;
		PreviewPoint[] points = projectedBlockPreviewPoints(x, y, w, h);
		drawBlockPreviewFaces(g, points, fill);
		drawBlockPreviewEdges(g, points, outline);
	}

	private static PreviewPoint[] projectedBlockPreviewPoints(int x, int y, int w, int h) {
		double[][] vertices = {
			{ -0.5, -0.5, -0.5 },
			{ 0.5, -0.5, -0.5 },
			{ 0.5, 0.5, -0.5 },
			{ -0.5, 0.5, -0.5 },
			{ -0.5, -0.5, 0.5 },
			{ 0.5, -0.5, 0.5 },
			{ 0.5, 0.5, 0.5 },
			{ -0.5, 0.5, 0.5 }
		};
		double[] sx = new double[vertices.length];
		double[] sy = new double[vertices.length];
		double[] depth = new double[vertices.length];
		double minX = Double.POSITIVE_INFINITY;
		double minY = Double.POSITIVE_INFINITY;
		double maxX = Double.NEGATIVE_INFINITY;
		double maxY = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < vertices.length; i++) {
			double vx = vertices[i][0];
			double vy = vertices[i][1];
			double vz = vertices[i][2];
			sx[i] = (vx - vz) * 0.65;
			sy[i] = -vy * 0.84 + (vx + vz) * 0.24;
			depth[i] = vx + vz;
			minX = Math.min(minX, sx[i]);
			minY = Math.min(minY, sy[i]);
			maxX = Math.max(maxX, sx[i]);
			maxY = Math.max(maxY, sy[i]);
		}
		double scale = Math.min(w / Math.max(0.001, maxX - minX), h / Math.max(0.001, maxY - minY)) * 0.92;
		double centerX = x + w / 2.0;
		double centerY = y + h / 2.0 + scale * 0.03;
		double modelCenterX = (minX + maxX) * 0.5;
		double modelCenterY = (minY + maxY) * 0.5;
		PreviewPoint[] points = new PreviewPoint[vertices.length];
		for (int i = 0; i < vertices.length; i++) {
			points[i] = new PreviewPoint(
				(int)Math.round(centerX + (sx[i] - modelCenterX) * scale),
				(int)Math.round(centerY + (sy[i] - modelCenterY) * scale),
				(float)depth[i]
			);
		}
		return points;
	}

	private static void drawBlockPreviewFaces(GuiGraphics g, PreviewPoint[] points, int color) {
		if (points == null || points.length < 8 || ((color >>> 24) & 0xFF) <= 0) return;
		fillPreviewFace(g, points, color, 3, 2, 6, 7);
		fillPreviewFace(g, points, color, 1, 2, 6, 5);
		fillPreviewFace(g, points, color, 4, 5, 6, 7);
	}

	private static void fillPreviewFace(GuiGraphics g, PreviewPoint[] points, int color, int a, int b, int c, int d) {
		fillPolygon(
			g,
			new int[] { points[a].x, points[b].x, points[c].x, points[d].x },
			new int[] { points[a].y, points[b].y, points[c].y, points[d].y },
			color
		);
	}

	private static void drawBlockPreviewEdges(GuiGraphics g, PreviewPoint[] points, int color) {
		if (points == null || points.length < 8) return;
		int[][] edges = {
			{ 0, 1 }, { 1, 5 }, { 5, 4 }, { 4, 0 },
			{ 3, 2 }, { 2, 6 }, { 6, 7 }, { 7, 3 },
			{ 0, 3 }, { 1, 2 }, { 5, 6 }, { 4, 7 }
		};
		for (int[] edge : edges) {
			PreviewPoint a = points[edge[0]];
			PreviewPoint b = points[edge[1]];
			drawPreviewLine(g, a.x, a.y, b.x, b.y, color);
		}
	}

	private static void drawPreviewLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
		if (g == null || ((color >>> 24) & 0xFF) <= 0) return;
		int dx = Math.abs(x1 - x0);
		int dy = Math.abs(y1 - y0);
		int sx = x0 < x1 ? 1 : -1;
		int sy = y0 < y1 ? 1 : -1;
		int err = dx - dy;
		int x = x0;
		int y = y0;
		while (true) {
			g.fill(x, y, x + 1, y + 1, color);
			if (x == x1 && y == y1) break;
			int e2 = err * 2;
			if (e2 > -dy) {
				err -= dy;
				x += sx;
			}
			if (e2 < dx) {
				err += dx;
				y += sy;
			}
		}
	}

	private static void fillPolygon(GuiGraphics g, int[] xs, int[] ys, int color) {
		if (g == null || xs == null || ys == null || xs.length != ys.length || xs.length < 3) return;
		int minY = ys[0];
		int maxY = ys[0];
		for (int yy : ys) {
			minY = Math.min(minY, yy);
			maxY = Math.max(maxY, yy);
		}
		int[] intersections = new int[xs.length];
		for (int y = minY; y <= maxY; y++) {
			int count = 0;
			for (int i = 0; i < xs.length; i++) {
				int j = (i + 1) % xs.length;
				int y0 = ys[i];
				int y1 = ys[j];
				if ((y0 <= y && y1 > y) || (y1 <= y && y0 > y)) {
					intersections[count++] = xs[i] + Math.round((y - y0) * (xs[j] - xs[i]) / (float)(y1 - y0));
				}
			}
			for (int i = 1; i < count; i++) {
				int value = intersections[i];
				int k = i - 1;
				while (k >= 0 && intersections[k] > value) {
					intersections[k + 1] = intersections[k];
					k--;
				}
				intersections[k + 1] = value;
			}
			for (int i = 0; i + 1 < count; i += 2) {
				g.fill(intersections[i], y, intersections[i + 1] + 1, y + 1, color);
			}
		}
	}

	private record PreviewPoint(int x, int y, float depth) {}

	void renderDeletePresetModal(GuiGraphics g, int mouseX, int mouseY) {
		if (screen.deleteModalPreset == null) return;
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
		g.pose().pushMatrix();
		g.pose().translate(x + modalW / 2.0F, y + modalH / 2.0F);
		g.pose().scale(scale, scale);
		g.pose().translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		g.fill(x - 3, y - 3, x + modalW + 3, y + modalH + 3, 0x70353D48);
		g.fill(x, y, x + modalW, y + modalH, 0xEE11161C);
		g.renderOutline(x, y, modalW, modalH, 0x90606A75);

		g.drawCenteredString(font, Component.literal("Delete Preset"), x + modalW / 2, y + 16, UiTheme.TEXT);
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);

		String name = screen.deleteModalPreset.name != null && !screen.deleteModalPreset.name.isBlank() ? screen.deleteModalPreset.name : "Preset";
		if (screen.deleteModalShowImpact) {
			g.drawString(font, Component.literal("Are you sure you want to delete " + name + "?"), x + 18, y + 50, UiTheme.TEXT, false);
		} else {
			g.drawString(font, Component.literal("You have modified this preset."), x + 18, y + 48, UiTheme.TEXT, false);
			g.drawString(font, Component.literal("Are you sure you want to delete " + name + "?"), x + 18, y + 64, UiTheme.TEXT_MUTED, false);
		}

		int labelY = y + 72;
		if (screen.deleteModalShowImpact) {
			int countsX = x + 18;
			int countsY = y + 72;
			int countsW = modalW - 36;
			int countsH = 62;
			g.fill(countsX, countsY, countsX + countsW, countsY + countsH, 0x3A111820);
			g.renderOutline(countsX, countsY, countsW, countsH, 0x604F5964);
			g.blit(RenderPipelines.GUI_TEXTURED, PresetLibraryScreen.GLOBAL_ICON, countsX + 13, countsY + 12, 0.0F, 0.0F, 16, 16, 16, 16, UiTheme.TEXT);
			g.blit(RenderPipelines.GUI_TEXTURED, PresetLibraryScreen.DATA_ICON, countsX + 13, countsY + 38, 0.0F, 0.0F, 16, 16, 16, 16, UiTheme.TEXT);
			g.drawString(font, Component.literal("This world: " + formatWaypointCount(screen.deleteModalCounts.currentWorld())), countsX + 40, countsY + 16, UiTheme.TEXT_MUTED, false);
			g.drawString(font, Component.literal("Other saves: " + formatWaypointCount(screen.deleteModalCounts.otherWorlds())), countsX + 40, countsY + 42, UiTheme.TEXT_MUTED, false);

			labelY = y + 152;
			g.drawString(font, Component.literal("Remap these waypoints to:"), x + 18, labelY, UiTheme.TEXT_MUTED, false);
			renderDeleteReplacementDropdown(g, x + 18, labelY + 18, modalW - 36, 46, mouseX, mouseY);
		}

		int buttonY = y + modalH - 42;
		int deleteW = 146;
		int cancelW = 102;
		int gap = 10;
		int deleteX = x + 18;
		int cancelX = x + modalW - 18 - cancelW;
		boolean deleteActive = screen.deleteModalCounts.total() <= 0 || screen.deleteModalReplacement != null;
		renderModalButton(g, deleteX, buttonY, deleteW, 28, "Delete Preset", true, false, deleteActive, mouseX, mouseY);
		renderModalButton(g, cancelX, buttonY, cancelW, 28, "Cancel", false, false, true, mouseX, mouseY);
		if (screen.deleteModalShowImpact) {
			renderDeleteReplacementDropdownMenu(g, x + 18, labelY + 18, modalW - 36, 46, mouseX, mouseY);
		}
		g.pose().popMatrix();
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
		int bg = active ? 0x3A111820 : 0x24111820;
		g.fill(x, y, x + w, y + h, bg);
		g.renderOutline(x, y, w, h, active ? 0x604F5964 : 0x404F5964);
		if (screen.deleteModalReplacement != null) {
			renderPresetPreviewBox(g, screen.deleteModalReplacement, x + 1, y + 1, h - 2, h - 2);
			String label = LabelPresetStore.displayName(screen.deleteModalReplacement);
			int labelX = x + h + 10;
			int maxW = Math.max(20, w - h - 34);
			if (font.width(label) > maxW && maxW > font.width("...")) {
				label = font.plainSubstrByWidth(label, maxW - font.width("...")) + "...";
			}
			g.drawString(font, Component.literal(label), labelX, y + (h - font.lineHeight) / 2, active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);
		}
		drawDownChevron(g, x + w - 18, y + h / 2 - 2, active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE);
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
		g.fill(x, menuY, x + w, menuY + visibleH, 0xF011161C);
		g.renderOutline(x, menuY, w, visibleH, 0x90606A75);
		g.enableScissor(x, menuY, x + w, menuY + visibleH);
		int start = Math.max(0, (int)(screen.deleteModalDropdownScroll / rowH));
		int offset = -(int)Math.round(screen.deleteModalDropdownScroll - start * rowH);
		for (int i = start; i < screen.deleteModalReplacements.size(); i++) {
			LabelPreset preset = screen.deleteModalReplacements.get(i);
			int rowY = menuY + offset + (i - start) * rowH;
			if (rowY >= menuY + menuH) break;
			if (rowY + rowH <= menuY) continue;
			boolean hovered = screen.deleteModalDropdownOpen && mouseX >= x && mouseX <= x + w && mouseY >= Math.max(menuY, rowY) && mouseY <= Math.min(menuY + visibleH, rowY + rowH);
			g.fill(x + 1, rowY + 1, x + w - 1, rowY + rowH - 1, hovered ? 0x4A202831 : 0x00111111);
			renderPresetPreviewBox(g, preset, x + 1, rowY + 1, rowH - 2, rowH - 2);
			String label = LabelPresetStore.displayName(preset);
			int maxW = Math.max(20, w - rowH - 14);
			if (font.width(label) > maxW && maxW > font.width("...")) {
				label = font.plainSubstrByWidth(label, maxW - font.width("...")) + "...";
			}
			g.drawString(font, Component.literal(label), x + rowH + 10, rowY + (rowH - font.lineHeight) / 2, UiTheme.TEXT, false);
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

	void renderModalButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean danger, boolean active, int mouseX, int mouseY) {
		renderModalButton(g, x, y, w, h, label, danger, false, active, mouseX, mouseY);
	}

	void renderModalButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean danger, boolean primary, boolean active, int mouseX, int mouseY) {
		boolean hovered = active && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = !active
			? UiTheme.CONTROL_BG_DISABLED
			: danger
				? (hovered ? 0x60401C1C : 0x40241111)
				: primary
					? (hovered ? 0xC03575D8 : 0xAA1F4D8D)
					: (hovered ? UiTheme.CONTROL_BG_HOVER : UiTheme.CONTROL_BG);
		int border = danger
			? (active ? 0xFFFF5555 : 0xB0AA3333)
			: primary
				? (active ? UiTheme.ACCENT : UiTheme.CONTROL_BORDER)
				: (hovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);
		int color = danger ? (active ? 0xFFFF6666 : 0xFF7A4D4D) : (active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE);
		g.fill(x, y, x + w, y + h, bg);
		g.renderOutline(x, y, w, h, border);
		if (danger) {
			int iconSize = 16;
			int gap = 8;
			int groupW = iconSize + gap + font.width(label);
			int groupX = x + (w - groupW) / 2;
			g.blit(RenderPipelines.GUI_TEXTURED, PresetLibraryScreen.DELETE_ICON, groupX, y + (h - iconSize) / 2, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, color);
			g.drawString(font, Component.literal(label), groupX + iconSize + gap, y + (h - font.lineHeight) / 2 + 1, color, false);
		} else {
			g.drawCenteredString(font, Component.literal(label), x + w / 2, y + (h - font.lineHeight) / 2 + 1, color);
		}
	}

	void renderImportOpenButton(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = hovered ? UiTheme.CONTROL_BG_HOVER : UiTheme.CONTROL_BG;
		int border = hovered ? UiTheme.ACCENT : UiTheme.CONTROL_BORDER_HOVER;
		g.fill(x, y, x + w, y + h, bg);
		g.renderOutline(x, y, w, h, border);
		int iconSize = 16;
		String label = "Open File...";
		int gap = 7;
		int groupW = iconSize + gap + font.width(label);
		int groupX = x + (w - groupW) / 2;
		int iconY = y + (h - iconSize) / 2;
		g.blit(RenderPipelines.GUI_TEXTURED, PresetLibraryScreen.FOLDER_OPEN_ICON, groupX, iconY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, 0xFFE8EEF6);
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

	private void drawModalCloseX(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
		int color = mouseX >= x - 6 && mouseX <= x + 14 && mouseY >= y - 6 && mouseY <= y + 14 ? 0xFFFFFFFF : UiTheme.TEXT_MUTED;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		for (int i = 0; i < 13; i++) {
			g.fill(i, i, i + 2, i + 2, color);
			g.fill(12 - i, i, 14 - i, i + 2, color);
		}
		g.pose().popMatrix();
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
		int bg = selected ? 0x5A111B29 : (hovered ? 0x4A202831 : 0x3813171B);
		int border = selected ? UiTheme.ACCENT : (hovered ? UiTheme.CONTROL_BORDER_HOVER : 0x604F5964);
		g.fill(x, y, x + w, y + h, bg);
		g.renderOutline(x, y, w, h, border);
		int previewH = Math.max(58, h - 44);
		renderChecker(g, x + 1, y + 1, w - 2, previewH, 8);
		renderBuiltInPresetPreview(g, def, x + 8, y + 10, w - 16, Math.max(34, previewH - 14));
		String label = def != null ? def.displayName() : "";
		int maxLabelW = Math.max(20, w - 14);
		if (font.width(label) > maxLabelW && maxLabelW > font.width("...")) {
			label = font.plainSubstrByWidth(label, maxLabelW - font.width("...")) + "...";
		}
		g.drawCenteredString(font, Component.literal(label), x + w / 2, y + h - 22, selected ? UiTheme.TEXT : UiTheme.TEXT_MUTED);
	}

	void renderSelectedBuiltInPanel(GuiGraphics g, int x, int y, int w, int h) {
		BuiltInPresets.Definition def = screen.selectedBuiltIn;
		g.fill(x, y, x + w, y + h, 0x4213171B);
		g.renderOutline(x, y, w, h, 0x604F5964);
		int iconX = x + 24;
		int iconY = y + 19;
		drawSparkIcon(g, iconX, iconY, UiTheme.TEXT);
		String title = def != null ? def.displayName() : "Select a preset";
		int textX = x + 68;
		drawScaledString(g, title, textX, y + 13, 1.18F, UiTheme.TEXT);
		g.drawString(font, Component.literal(descriptionForBuiltIn(def)), textX, y + 33, UiTheme.TEXT_MUTED, false);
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
		if (comp == null || w <= 0 || h <= 0) return;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) return;
		screen.createPreviewWaypoint.setName("wWaypoint");
		screen.createPreviewWaypoint.setColor(LabelPresetColorService.previewRgb(preset));
		screen.createPreviewWaypoint.setIconId("screen.minecraftClient():grass_block");
		screen.createPreviewWaypoint.setLabelType(Waypoint.LabelType.STYLIST);
		screen.createPreviewWaypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		screen.createPreviewWaypoint.setLabelGlobals(globals);
		LabelCompositionRenderer.CompositionLayout layout = LabelCompositionRenderer.layoutLabelComposition(font, cfg, comp, screen.createPreviewWaypoint, distanceBlocks);
		float minX = Float.POSITIVE_INFINITY;
		float minY = Float.POSITIVE_INFINITY;
		float maxX = Float.NEGATIVE_INFINITY;
		float maxY = Float.NEGATIVE_INFINITY;
		if (layout != null) {
			for (LabelCompositionRenderer.CompositionElementLayout element : layout.elements) {
				if (element == null) continue;
				if (element.bgRect != null) {
					minX = Math.min(minX, element.bgRect.x);
					minY = Math.min(minY, element.bgRect.y);
					maxX = Math.max(maxX, element.bgRect.right());
					maxY = Math.max(maxY, element.bgRect.bottom());
				}
				if (element.contentRect != null) {
					minX = Math.min(minX, element.contentRect.x);
					minY = Math.min(minY, element.contentRect.y);
					maxX = Math.max(maxX, element.contentRect.right());
					maxY = Math.max(maxY, element.contentRect.bottom());
				}
			}
		}
		if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
			minX = -12.0F;
			minY = -12.0F;
			maxX = 12.0F;
			maxY = 12.0F;
		}
		float boundsW = Math.max(1.0F, maxX - minX);
		float boundsH = Math.max(1.0F, maxY - minY);
		float fit = Math.min(w / boundsW, h / boundsH);
		fit = Mth.clamp(fit, 0.22F, 3.0F);
		float cx = (minX + maxX) * 0.5F;
		float cy = (minY + maxY) * 0.5F;
		g.pose().pushMatrix();
		g.pose().translate(x + w / 2.0F, y + h / 2.0F);
		g.pose().scale(fit, fit);
		LabelCompositionRenderer.renderCompositionPreview(g, font, screen.minecraftClient(), cfg, comp, screen.createPreviewWaypoint, -cx, -cy, distanceBlocks, 1.0F);
		g.pose().popMatrix();
	}

	private void drawScaledString(GuiGraphics g, String text, int x, int y, float scale, int color) {
		if (text == null || text.isBlank()) return;
		float s = Math.max(0.5F, scale);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		g.drawString(font, Component.literal(text), 0, 0, color, false);
		g.pose().popMatrix();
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

	private static void drawSparkIcon(GuiGraphics g, int x, int y, int color) {
		g.fill(x + 6, y, x + 8, y + 14, color);
		g.fill(x, y + 6, x + 14, y + 8, color);
		g.fill(x + 18, y + 2, x + 20, y + 10, color);
		g.fill(x + 15, y + 5, x + 23, y + 7, color);
		g.fill(x + 13, y + 14, x + 15, y + 20, color);
		g.fill(x + 11, y + 16, x + 17, y + 18, color);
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
		int contentX = screen.panelX + PresetLibraryScreen.PAD + 8;
		int subtitleY = screen.panelY + PresetLibraryScreen.HEADER_H + 18;
		g.drawString(font, Component.literal("Manage, reorder, and share your waypoint presets."), contentX, subtitleY, UiTheme.TEXT_MUTED, false);
	}

	void renderMyPresetFooterHint(GuiGraphics g) {
		if (screen.hasActiveStatus()) return;
		int contentX = screen.panelX + PresetLibraryScreen.PAD + 8;
		String hint = "Drag and drop to reorder presets.";
		int doneW = 80;
		int createW = 104;
		int importW = 88;
		int gap = 7;
		int actionLeft = screen.panelX + screen.panelW - PresetLibraryScreen.PAD - doneW - gap - createW - gap - importW;
		int maxHintW = Math.max(40, actionLeft - contentX - 14);
		if (font.width(hint) > maxHintW && maxHintW > font.width("...")) {
			hint = font.plainSubstrByWidth(hint, maxHintW - font.width("...")) + "...";
		}
		g.drawString(font, Component.literal(hint), contentX, screen.myPresetFooterTextY(), UiTheme.TEXT_MUTED, false);
	}

	void renderMyPresetReservedZoneCovers(GuiGraphics g) {
		int fill = 0xFF0B0D10;
		int left = screen.panelX + 1;
		int right = screen.panelX + screen.panelW - 1;
		g.fill(left, screen.panelY + PresetLibraryScreen.HEADER_H, right, screen.myPresetRowsTop(), fill);
		g.fill(left, screen.myPresetRowsBottom(), right, screen.panelY + screen.panelH - 1, fill);
		renderMyPresetSubtitle(g);
		if (screen.hasActiveStatus()) {
			renderStatus(g);
		} else {
			renderMyPresetFooterHint(g);
		}
	}

}
