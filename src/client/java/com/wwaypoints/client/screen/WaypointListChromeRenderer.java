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
		int listTop,
		int listWidth,
		int listHeight,
		int detailsLeft,
		int detailsTop,
		int detailsWidth,
		boolean createMode
	) {
		int panelRight = windowLeft + windowWidth;
		int panelBottom = windowTop + windowHeight;
		guiGraphics.fill(windowLeft - 4, windowTop - 4, panelRight + 4, panelBottom + 4, UiTheme.themedColor(0x55000000, UiTheme.popupPanelShadow()));
		guiGraphics.fill(windowLeft, windowTop, panelRight, panelBottom, UiTheme.themedColor(0xC0101010, UiTheme.panelBg()));
		guiGraphics.fill(windowLeft, windowTop, panelRight, windowTop + 24, UiTheme.panelHeaderBg());
		guiGraphics.drawCenteredString(font, title, windowLeft + windowWidth / 2, windowTop + 8, titleColor());

		if (listWidth > 0) {
			guiGraphics.fill(listLeft - 6, listTop - 10, listLeft + listWidth + 6, listTop + listHeight + 6, UiTheme.themedColor(0x2B000000, UiTheme.controlBgStrong()));
		}
		int detailsBgTop = Math.max(windowTop + 24, detailsTop);
		guiGraphics.fill(detailsLeft - 6, detailsBgTop, detailsLeft + detailsWidth + 6, panelBottom - 12, UiTheme.themedColor(0x2B000000, UiTheme.controlBgStrong()));
		if (createMode) {
			guiGraphics.fill(detailsLeft - 6, detailsBgTop, detailsLeft + detailsWidth + 6, panelBottom - 12, 0x081A6FB3);
		}
	}

	private static int titleColor() {
		var account = com.wwaypoints.client.sharing.SharingAuthService.get().snapshot();
		boolean supporter = account.patreonConnected()
			&& (account.paid() || "Early Access".equalsIgnoreCase(account.membershipTier()));
		return supporter ? 0xFFFFC857 : UiTheme.themedColor(0xFFFFFFFF, UiTheme.text());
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
		guiGraphics.drawString(font, Component.literal(title), listLeft, sectionTitleY, UiTheme.text(), false);
		if (crumb != null && !crumb.isBlank()) {
			int x = listLeft + font.width(title) + 10;
			int maxW = Math.max(0, listWidth - (x - listLeft) - 4);
			if (maxW > 30) {
				guiGraphics.drawString(font, Component.literal(ellipsize.apply(crumb, maxW)), x, sectionTitleY, UiTheme.textSubtle(), false);
			}
		}
	}
}







