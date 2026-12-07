package com.wwaypoints.client.screen;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class SettingsComposerPropertiesRenderer {
	private SettingsComposerPropertiesRenderer() {
	}

	static void renderPanelFrame(SettingsScreen screen, GuiGraphics g) {
		int inset = SettingsComposerPanelGeometry.PANEL_BORDER_INSET;
		int left = screen.composerLayersPanelX - inset;
		int top = screen.composerLayersPanelY - inset;
		int right = screen.composerPropsPanelX + screen.composerPropsPanelW + inset;
		int bottom = screen.composerPropsPanelY + screen.composerPropsPanelH;
		int border = 822083583;
		g.fill(left, top, right, bottom, 536870912);
		UiRenderUtil.renderCleanOutline(g, left, top, right - left, bottom - top, border);
		int canvasSplit = screen.composerCanvasX - inset;
		int propertiesSplit = screen.composerPropsPanelX - inset;
		g.fill(canvasSplit, top + 1, canvasSplit + 1, bottom - 1, border);
		g.fill(propertiesSplit, top + 1, propertiesSplit + 1, bottom - 1, border);
		Font font = screen.screenFont();
		int titleY = UiRenderUtil.centeredTextY(top + 1, 14, font.lineHeight);
		g.drawString(font, Component.literal("Layers"), screen.composerLayersPanelX + 2, titleY, -2039584, false);
		g.drawString(font, Component.literal("Canvas"), screen.composerCanvasX + 2, titleY, -2039584, false);
		g.drawString(font, Component.literal("Properties"), screen.composerPropsPanelX + 2, titleY, -2039584, false);
	}

	static void renderSection(
		GuiGraphics g,
		Font font,
		String title,
		Identifier icon,
		int panelX,
		int panelW,
		int titleY,
		double scroll,
		int scrollTop,
		int scrollBottom,
		int scrollContentBottom,
		List<RowText> rows,
		Map<RowText, String> disclosureKeyByRow,
		Map<String, ComposerDisclosureClip> disclosureClips
	) {
		if (g == null || font == null || title == null || title.isEmpty()) {
			return;
		}
		int sectionX = panelX + 4;
		int sectionY = titleY - 6;
		int headerH = 34;
		int iconX = sectionX + 14;
		int iconY = sectionY + (headerH - 16) / 2;
		if (icon != null) {
			com.wwaypoints.client.compat.GuiCompat.blit(g, icon, iconX, iconY, 0.0F, 0.0F, 16, 16, 16, 16);
		}
		int titleX = icon != null ? iconX + 26 : sectionX + 14;
		int drawTitleY = UiRenderUtil.centeredTextY(sectionY, headerH, font.lineHeight);
		g.drawString(font, Component.literal(title), titleX, drawTitleY, -2039584, false);
		for (RowText row : rows) {
			renderRow(g, font, row, panelX, panelW, scroll, scrollTop, scrollBottom, disclosureKeyByRow, disclosureClips);
		}
		UiScrollTrack.pixels(panelX + panelW + 2, scrollTop, scrollBottom, scrollContentBottom, 18)
			.render(g, scroll, 0x30303030, 0xAA4C9AFF);
	}

	static void renderWidgets(
		GuiGraphics g,
		List<? extends GuiEventListener> children,
		Collection<AbstractWidget> scrollWidgets,
		Map<AbstractWidget, String> disclosureKeyByWidget,
		Map<String, ComposerDisclosureClip> disclosureClips,
		int panelX,
		int panelW,
		double scroll,
		int scrollTop,
		int scrollBottom,
		int mouseX,
		int mouseY,
		float delta
	) {
		if (g == null || scrollWidgets.isEmpty()) {
			return;
		}
		int panelRight = panelX + panelW;
		for (GuiEventListener child : children) {
			if (!(child instanceof AbstractWidget widget) || !scrollWidgets.contains(widget) || !(child instanceof Renderable renderable)) {
				continue;
			}
			String disclosureKey = disclosureKeyByWidget.get(widget);
			int clipTop = scrollTop;
			int clipBottom = scrollBottom;
			if (disclosureKey != null) {
				ComposerDisclosureClip clip = disclosureClips.get(disclosureKey);
				if (clip == null) {
					continue;
				}
				clipTop = Math.max(clipTop, (int)Math.round(clip.startY - scroll));
				clipBottom = Math.min(clipBottom, (int)Math.round(clip.animatedBottom - scroll));
			}
			if (clipBottom <= clipTop || !SettingsComposerPropsCoordinator.intersectsViewport(
				widget.getY(),
				widget.getHeight(),
				clipTop,
				clipBottom
			)) {
				continue;
			}
			g.enableScissor(panelX, clipTop, panelRight, clipBottom);
			int hoverY = mouseY >= clipTop && mouseY < clipBottom ? mouseY : -1;
			com.wwaypoints.client.compat.GuiCompat.render(renderable, g, mouseX, hoverY, delta);
			g.disableScissor();
		}
	}

	private static void renderRow(
		GuiGraphics g,
		Font font,
		RowText row,
		int panelX,
		int panelW,
		double scroll,
		int scrollTop,
		int scrollBottom,
		Map<RowText, String> disclosureKeyByRow,
		Map<String, ComposerDisclosureClip> disclosureClips
	) {
		int yy = (int)Math.round(row.y - scroll);
		String disclosureKey = disclosureKeyByRow.get(row);
		int clipTop = scrollTop;
		int clipBottom = scrollBottom;
		if (disclosureKey != null) {
			ComposerDisclosureClip clip = disclosureClips.get(disclosureKey);
			if (clip == null) {
				return;
			}
			clipTop = Math.max(clipTop, (int)Math.round(clip.startY - scroll));
			clipBottom = Math.min(clipBottom, (int)Math.round(clip.animatedBottom - scroll));
		}
		if (clipBottom <= clipTop || !SettingsComposerPropsCoordinator.intersectsViewport(yy, row.boxHeight, clipTop, clipBottom)) {
			return;
		}
        Component label = fitLabel(font, row.label, row.w);
		boolean clipRow = yy < clipTop || yy + row.boxHeight > clipBottom;
		if (clipRow) {
			g.enableScissor(panelX, clipTop, panelX + panelW, clipBottom);
		}
		g.drawString(font, label, row.x, yy + labelOffset(font, row.boxHeight), row.labelColor, false);
		if (clipRow) {
			g.disableScissor();
		}
	}
    static Component fitLabel(Font font, String source, int width) {
        String label = source != null ? source : "";
        if (font.width(label) > width) {
            int suffixWidth = font.width("...");
            label = width > suffixWidth ? font.plainSubstrByWidth(label, width - suffixWidth) + "..."
                : font.plainSubstrByWidth(label, Math.max(0, width));
        }
        return Component.literal(label);
    }

    static int labelOffset(Font font, int rowHeight) {
        return UiRenderUtil.centeredTextY(0, rowHeight, font.lineHeight);
    }
}







