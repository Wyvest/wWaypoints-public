package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.function.BiFunction;

final class WaypointListChromeRenderer {
	private WaypointListChromeRenderer() {
	}

	static void renderWindowChrome(
		GuiGraphics guiGraphics,
		Font font,
		Component title,
		int windowLeft,
		int windowTop,
		int windowWidth,
		int windowHeight,
		int listLeft,
		int listWidth,
		int detailsLeft,
		int detailsWidth,
		boolean createMode
	) {
		int panelRight = windowLeft + windowWidth;
		int panelBottom = windowTop + windowHeight;
		guiGraphics.fill(windowLeft - 4, windowTop - 4, panelRight + 4, panelBottom + 4, 0x55000000);
		guiGraphics.fill(windowLeft, windowTop, panelRight, panelBottom, 0xC0101010);
		guiGraphics.fill(windowLeft, windowTop, panelRight, windowTop + 24, 0x80202020);
		guiGraphics.drawCenteredString(font, title, windowLeft + windowWidth / 2, UiRenderUtil.centeredTextY(windowTop, 24, font.lineHeight), titleColor());

		int bodyTop = windowTop + 24;
		int bodyBottom = panelBottom - 12;
		if (listWidth > 0) {
			guiGraphics.fill(listLeft - 6, bodyTop, listLeft + listWidth + 6, bodyBottom, 0x2B000000);
		}
		guiGraphics.fill(detailsLeft - 6, bodyTop, detailsLeft + detailsWidth + 6, bodyBottom, 0x2B000000);
		if (createMode) {
			guiGraphics.fill(detailsLeft - 6, bodyTop, detailsLeft + detailsWidth + 6, bodyBottom, 0x081A6FB3);
		}
	}

	private static int titleColor() {
		var account = com.wwaypoints.client.sharing.SharingAuthService.get().snapshot();
		boolean supporter = account.patreonConnected()
			&& (account.paid() || "Early Access".equalsIgnoreCase(account.membershipTier()));
		return supporter ? 0xFFFFC857 : 0xFFFFFFFF;
	}

	static void renderListTitle(
		GuiGraphics guiGraphics,
		Font font,
		String title,
		String crumb,
		int listLeft,
		int listWidth,
		int sectionTitleY,
		BiFunction<String, Integer, String> ellipsize
	) {
		guiGraphics.drawString(font, Component.literal(title), listLeft, sectionTitleY, UiTheme.TEXT, false);
		if (crumb != null && !crumb.isBlank()) {
			int x = listLeft + font.width(title) + 10;
			int maxW = Math.max(0, listWidth - (x - listLeft) - 4);
			if (maxW > 30) {
				guiGraphics.drawString(font, Component.literal(ellipsize.apply(crumb, maxW)), x, sectionTitleY, UiTheme.TEXT_SUBTLE, false);
			}
		}
	}
}







