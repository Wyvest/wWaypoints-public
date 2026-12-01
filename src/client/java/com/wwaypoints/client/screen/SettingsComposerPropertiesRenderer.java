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

	static void renderPanel(GuiGraphics g, Font font, int x, int y, int w, int h, String title) {
		int x0 = x - 6;
		int y0 = y - 6;
		int x1 = x + w + 6;
		int y1 = y + h;
		g.fill(x0, y0, x1, y1, 536870912);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x0, y0, x1 - x0, y1 - y0, 822083583);
		if (title != null && !title.isEmpty()) {
			g.drawString(font, Component.literal(title), x + 2, y0 + 5, UiTheme.themedColor(-2039584, UiTheme.text()), false);
		}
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
		int drawTitleY = sectionY + (headerH - 9) / 2 + 1;
		g.drawString(font, Component.literal(title), titleX, drawTitleY, UiTheme.themedColor(-2039584, UiTheme.text()), false);
		for (RowText row : rows) {
			renderRow(g, font, row, panelX, panelW, scroll, scrollTop, scrollBottom, disclosureKeyByRow, disclosureClips);
		}
		int viewportH = Math.max(1, scrollBottom - scrollTop);
		int contentH = Math.max(0, scrollContentBottom - scrollTop);
		if (contentH > viewportH) {
			int trackX = panelX + panelW + 2;
			int trackY = scrollTop;
			int trackH = viewportH;
			UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackY, trackH, viewportH, contentH, scroll, 18);
			g.fill(trackX, trackY, trackX + 2, trackY + trackH, 0x30303030);
			if (thumb != null) {
				g.fill(trackX, thumb.y(), trackX + 2, thumb.y() + thumb.height(), 0xAA4C9AFF);
			}
		}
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
			com.wwaypoints.client.compat.GuiCompat.render(renderable, g, mouseX, mouseY, delta);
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
		if (yy + row.boxHeight < scrollTop || yy > scrollBottom) {
			return;
		}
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
			if (clipBottom <= clipTop || yy >= clipBottom || yy + row.boxHeight <= clipTop) {
				return;
			}
		}
        Component label = fitLabel(font, row.label, row.w);
		boolean clipRow = disclosureKey != null && (yy < clipTop || yy + row.boxHeight > clipBottom);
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
        return Math.max(0, (rowHeight - font.lineHeight) / 2) + 1;
    }
}







