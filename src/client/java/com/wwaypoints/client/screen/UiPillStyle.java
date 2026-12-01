package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

/** Shared Settings navigation and invitation-filter pill appearance. */
final class UiPillStyle {
	private UiPillStyle() {}

	static void renderContainer(GuiGraphics graphics, int x0, int y0, int x1, int y1, boolean primary) {
		UiRenderUtil.fillRounded(graphics, x0, y0, x1, y1, primary ? 1342703624 : 805832712);
		UiRenderUtil.outlineRounded(graphics, x0, y0, x1, y1, 822083583);
	}

	static void renderPill(GuiGraphics graphics, int x0, int y0, int x1, int y1, boolean selected, boolean hovered) {
		if (selected) {
			UiRenderUtil.fillRounded(graphics, x0, y0, x1, y1, UiTheme.themedColor(-14009771, UiTheme.rowSelectedBg()));
			UiRenderUtil.outlineRounded(graphics, x0, y0, x1, y1, UiTheme.themedColor(-11756801, UiTheme.panelBorderStrong()));
		} else if (hovered) {
			UiRenderUtil.fillRounded(graphics, x0, y0, x1, y1, UiTheme.themedColor(536870911, UiTheme.rowHoverBg()));
		}
	}

	static int labelColor(float selectionOverlap) {
		return UiRenderUtil.argbLerp(UiTheme.themedColor(-4208688, UiTheme.textMuted()),
			UiTheme.themedColor(-1381654, UiTheme.text()), selectionOverlap);
	}
}
