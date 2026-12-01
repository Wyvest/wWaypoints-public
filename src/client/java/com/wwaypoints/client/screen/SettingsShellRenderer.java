package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;

final class SettingsShellRenderer {
	static final int SECTION_BODY_OFFSET = 18;
	private static final int CARD_GUTTER = 8;
	private static final int ROW_DIVIDER_OFFSET = 4;
	private SettingsShellRenderer() {
	}

	static void renderCards(
		GuiGraphics guiGraphics,
		List<ContentCard> contentCards,
		List<RowText> rows,
		int panelLeft,
		int panelRight,
		int contentTop,
		int contentBottom,
		int contentScroll
	) {
		if (contentCards == null || contentCards.isEmpty()) {
			return;
		}
		int cardLeft = panelLeft + CARD_GUTTER;
		int cardRight = panelRight - CARD_GUTTER;
		for (int i = 0; i < contentCards.size(); i++) {
			ContentCard card = contentCards.get(i);
			int top = cardBodyTop(card) - contentScroll;
			int bottom = card.bottom() - contentScroll;
			if (bottom > top + 4 && bottom >= contentTop && top <= contentBottom) {
				UiRenderUtil.fillRounded(guiGraphics, cardLeft, top, cardRight, bottom, UiTheme.controlBgStrong());
				UiRenderUtil.outlineRounded(guiGraphics, cardLeft, top, cardRight, bottom, UiTheme.panelBorder());
				boolean first = true;
				for (RowText row : rows) {
					int rowY = row.y - contentScroll;
					if (rowY < top || rowY >= bottom) continue;
					if (!first) guiGraphics.fill(cardLeft + 1, rowY - ROW_DIVIDER_OFFSET, cardRight - 1, rowY - ROW_DIVIDER_OFFSET + 1, UiTheme.panelBorder());
					first = false;
				}
			}
		}
	}

	private static int cardBodyTop(ContentCard card) {
		return card.top() + SECTION_BODY_OFFSET + 2;
	}

	static SettingsSearchHighlight.Bounds rowHighlightBounds(List<ContentCard> cards, List<RowText> rows,
		int panelLeft, int panelRight, String section, String label) {
		for (ContentCard card : cards) {
			if (!java.util.Objects.equals(card.title(), section)) continue;
			RowText previous = null;
			for (RowText row : rows) {
				if (row.y < cardBodyTop(card) || row.y >= card.bottom()) continue;
				if (java.util.Objects.equals(row.label, label)) {
					int bottom = card.bottom();
					for (RowText next : rows) {
						if (next.y > row.y && next.y < card.bottom()) {
							bottom = Math.min(bottom, next.y - ROW_DIVIDER_OFFSET + 1);
						}
					}
					int top = previous == null ? cardBodyTop(card) : row.y - ROW_DIVIDER_OFFSET;
					return new SettingsSearchHighlight.Bounds(panelLeft + CARD_GUTTER, top,
						panelRight - panelLeft - 2 * CARD_GUTTER, bottom - top,
						previous == null, bottom == card.bottom());
				}
				previous = row;
			}
		}
		return null;
	}

	static boolean pageUsesCards(SettingsScreen.Page page, boolean searchActive) {
		return searchActive || page != SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && page != SettingsScreen.Page.TEMPLATES;
	}

	static void buildCards(
		List<ContentCard> contentCards,
		boolean pageUsesCards,
		List<SettingsHeader> headers,
		Map<AbstractWidget, Integer> contentBaseY,
		List<RowText> rowTexts,
		int contentTop
	) {
		contentCards.clear();
		if (!pageUsesCards || headers.isEmpty()) {
			return;
		}
		int maxY = contentTop;
		for (Map.Entry<AbstractWidget, Integer> entry : contentBaseY.entrySet()) {
			AbstractWidget widget = entry.getKey();
			int baseY = entry.getValue();
			maxY = Math.max(maxY, baseY + widget.getHeight());
		}
		for (RowText row : rowTexts) {
			maxY = Math.max(maxY, row.y + row.boxHeight);
		}
		int cardGap = 10;
		int padTop = 6;
		int padBottom = 8;
		for (int i = 0; i < headers.size(); i++) {
			SettingsHeader header = headers.get(i);
			int top = header.y - padTop;
			int bottom = i + 1 < headers.size() ? headers.get(i + 1).y - cardGap : maxY + padBottom;
			if (bottom > top + 8) {
				contentCards.add(new ContentCard(top, bottom, header.text));
			}
		}
	}

	static void renderSettingsShell(
		GuiGraphics guiGraphics,
		Font font,
		int sidebarX0,
		int sidebarX1,
		int panelX0,
		int panelX1,
		int panelTop,
		int panelBottom,
		int sidebarLeft,
		int sidebarWidth,
		EditBox settingsSearchBox,
		boolean searchActive
	) {
		renderSettingsShell(guiGraphics, font, sidebarX0, sidebarX1, panelX0, panelX1, panelTop, panelBottom, sidebarLeft, sidebarWidth, settingsSearchBox, searchActive, true);
	}

	static void renderSettingsShellText(
		GuiGraphics guiGraphics,
		Font font,
		int sidebarLeft,
		int sidebarWidth,
		int panelTop,
		EditBox settingsSearchBox,
		boolean searchActive
	) {
		if (font == null) {
			return;
		}

		renderSearchBoxChrome(guiGraphics, settingsSearchBox, searchActive);
	}

	private static void renderSettingsShell(
		GuiGraphics guiGraphics,
		Font font,
		int sidebarX0,
		int sidebarX1,
		int panelX0,
		int panelX1,
		int panelTop,
		int panelBottom,
		int sidebarLeft,
		int sidebarWidth,
		EditBox settingsSearchBox,
		boolean searchActive,
		boolean drawText
	) {
		int y0 = panelTop - 6;
		int divider = sidebarX1 - 2;
		guiGraphics.fill(sidebarX0, y0, panelX1, y0 + SettingsTopControlsFactory.HEADER_HEIGHT, UiTheme.panelHeaderBg());
		guiGraphics.fill(sidebarX0, y0, divider, panelBottom, UiTheme.panelHeaderBg());
		guiGraphics.fill(divider, y0, panelX1, panelBottom, UiTheme.panelBg());
		guiGraphics.fill(divider, y0, divider + 1, panelBottom, UiTheme.panelBorder());
		guiGraphics.fill(sidebarX0, y0 + SettingsTopControlsFactory.HEADER_HEIGHT - 1,
			panelX1, y0 + SettingsTopControlsFactory.HEADER_HEIGHT, UiTheme.panelBorder());
		if (drawText && font != null) renderSearchBoxChrome(guiGraphics, settingsSearchBox, searchActive);
	}

	static void renderWindowFrame(GuiGraphics guiGraphics, int frameLeft, int frameTop, int frameRight, int frameBottom) {
		guiGraphics.fill(frameLeft - 4, frameTop - 4, frameRight + 4, frameBottom + 4, 1426063360);
		guiGraphics.fill(frameLeft, frameTop, frameRight, frameBottom, UiTheme.panelBg());
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, frameLeft, frameTop, frameRight - frameLeft, frameBottom - frameTop, UiTheme.panelBorderStrong());
	}

	static void renderSearchBoxChrome(GuiGraphics guiGraphics, EditBox settingsSearchBox, boolean searchActive) {
		if (settingsSearchBox == null) {
			return;
		}
		if (settingsSearchBox instanceof OffsetEditBox box && box.glassyChrome) {
			return;
		}
		int x = settingsSearchBox.getX() - 4;
		int y = settingsSearchBox.getY() - 2;
		int w = settingsSearchBox.getWidth() + 8;
		int h = settingsSearchBox.getHeight() + 4;
		boolean active = settingsSearchBox.isFocused() || searchActive;
		guiGraphics.fill(x, y, x + w, y + h, active ? UiTheme.themedColor(0x70101010, UiTheme.inputBgFocused())
			: UiTheme.themedColor(0x58101010, UiTheme.inputBg()));
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, active ? -11756801 : UiTheme.panelBorder());
	}
}







