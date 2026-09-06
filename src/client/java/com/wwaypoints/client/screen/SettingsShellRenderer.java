package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;

final class SettingsShellRenderer {
	private SettingsShellRenderer() {
	}

	static void renderCards(
		GuiGraphics guiGraphics,
		List<ContentCard> contentCards,
		int panelLeft,
		int panelRight,
		int contentTop,
		int contentBottom,
		int contentScroll
	) {
		if (contentCards == null || contentCards.isEmpty()) {
			return;
		}
		int cardLeft = panelLeft + 8;
		int cardRight = panelRight - 8;
		for (int i = 0; i < contentCards.size(); i++) {
			ContentCard card = contentCards.get(i);
			int top = card.top() - contentScroll;
			int bottom = card.bottom() - contentScroll;
			if (bottom >= contentTop && top <= contentBottom) {
				UiRenderUtil.fillRounded(guiGraphics, cardLeft, top, cardRight, bottom, 806622228);
				UiRenderUtil.outlineRounded(guiGraphics, cardLeft, top, cardRight, bottom, 822083583);
			}
		}
	}

	static boolean pageUsesCards(SettingsScreen.Page page, boolean searchActive) {
		return page != SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && page != SettingsScreen.Page.TEMPLATES && !searchActive;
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
		guiGraphics.drawCenteredString(font, Component.literal("wWaypoints"), sidebarLeft + sidebarWidth / 2, panelTop + 2, -1381654);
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
		int y1 = panelBottom;
		guiGraphics.fill(sidebarX0, y0, sidebarX1, y1, -1341124592);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, sidebarX0, y0, sidebarX1 - sidebarX0, y1 - y0, 822083583);
		guiGraphics.fill(sidebarX0, y0, sidebarX1, y0 + SettingsTopControlsFactory.HEADER_HEIGHT, -2145378272);
		guiGraphics.fill(panelX0, y0, panelX1, y1, -1341124592);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, panelX0, y0, panelX1 - panelX0, y1 - y0, 822083583);
		guiGraphics.fill(panelX0, y0, panelX1, y0 + SettingsTopControlsFactory.HEADER_HEIGHT, -2145378272);
		if (drawText && font != null) {
			guiGraphics.drawCenteredString(font, Component.literal("wWaypoints"), sidebarLeft + sidebarWidth / 2, panelTop + 2, -1381654);
			renderSearchBoxChrome(guiGraphics, settingsSearchBox, searchActive);
		}
	}

	static void renderWindowFrame(GuiGraphics guiGraphics, int frameLeft, int frameTop, int frameRight, int frameBottom) {
		guiGraphics.fill(frameLeft - 4, frameTop - 4, frameRight + 4, frameBottom + 4, 1426063360);
		guiGraphics.fill(frameLeft, frameTop, frameRight, frameBottom, -1341124592);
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
		guiGraphics.fill(x, y, x + w, y + h, active ? 0x70101010 : 0x58101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, active ? -11756801 : 822083583);
	}
}







