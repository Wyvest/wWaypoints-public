package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Shared visual hierarchy for the data transfer dialogs. Coordinates are menu-local. */
public final class ImportUiChrome {
	static final int HEADER_HEIGHT = 28;
	public static final int ACTION_FOOTER_HEIGHT = 44;

	private ImportUiChrome() {}

	public interface ScaleOwner { float importUiScale(); }

	public static float parentScale(net.minecraft.client.gui.screens.Screen parent) {
		var content = ScreenPopupHost.activeContent(parent);
		if (content instanceof ScaleOwner owner) return owner.importUiScale();
		if (content instanceof SettingsScreen settings) return settings.screenScale;
		return com.wwaypoints.client.UiScale.menuScaleFactor(net.minecraft.client.Minecraft.getInstance(), com.wwaypoints.WaypointsClient.getConfig());
	}

	public static void frame(GuiGraphics g, Font font, Component title, int x, int y, int w, int h) {
		frame(g, font, title, x, y, w, h, ACTION_FOOTER_HEIGHT);
	}

	public static void frame(GuiGraphics g, Font font, Component title, int x, int y, int w, int h, int footerHeight) {
		g.fill(x - 4, y - 4, x + w + 4, y + h + 4, UiTheme.POPUP_PANEL_SHADOW);
		g.fill(x, y, x + w, y + h, UiTheme.POPUP_PANEL_BG);
		g.fill(x, y, x + w, y + HEADER_HEIGHT, UiTheme.POPUP_HEADER_BG);
		GuiCompat.renderOutline(g, x, y, w, h, UiTheme.PANEL_BORDER);
		g.drawString(font, title, x + 14, UiRenderUtil.centeredTextY(y, HEADER_HEIGHT, font.lineHeight), UiTheme.TEXT, false);
		g.hLine(x + 1, x + w - 2, y + HEADER_HEIGHT, UiTheme.PANEL_BORDER);
		g.hLine(x + 14, x + w - 15, y + h - footerHeight, UiTheme.PANEL_BORDER);
	}

	public static UiTextureButton closeButton(int right, int top, Runnable close) {
		return UiDialogClose.button(right, top, HEADER_HEIGHT, close);
	}

	public static int footerActionTop(int bottom, int footerHeight, int actionHeight) {
		return bottom - (footerHeight + actionHeight) / 2;
	}

	public static void section(GuiGraphics g, Font font, String title, int x, int y) {
		g.drawString(font, Component.literal(title), x, y, UiTheme.TEXT, false);
	}

	public static void listScrollbar(GuiGraphics g, int x, int y, int w, int h, int contentH, int scroll) {
		if (contentH <= h) return;
		var thumb = UiListViewport.scrollbarThumb(y, h, h, contentH, scroll, 18);
		if (thumb == null) return;
		g.fill(x + w - 5, y, x + w - 3, y + h, UiTheme.PANEL_BORDER);
		g.fill(x + w - 5, thumb.y(), x + w - 3, thumb.y() + thumb.height(), UiTheme.TEXT_SUBTLE);
	}

	public static int listScrollAt(double mx, double my, int x, int y, int w, int h, int contentH) {
		if (contentH <= h || !UiListViewport.scrollbarTrackContains(mx, my, x + w - 5, y, h, 6)) return -1;
		var thumb = UiListViewport.scrollbarThumb(y, h, h, contentH, 0, 18);
		return thumb == null ? -1 : UiListViewport.clampPixelScroll((int)Math.round(
			UiListViewport.scrollForScrollbarClick(my, thumb.height() / 2.0, y, h, h, contentH, 18)), contentH - h);
	}

	public static String destination() {
		var mc = net.minecraft.client.Minecraft.getInstance();
		return mc.level == null ? "Join a world or server to import." : "Into: " + ImportExportDataService.currentWorldOrServerLabel(mc);
	}

	public static int paragraph(GuiGraphics g, Font font, String text, int x, int y, int width, int color) {
		for (var line : font.split(Component.literal(text), Math.max(1, width))) {
			g.drawString(font, line, x, y, color, false);
			y += font.lineHeight + 3;
		}
		return y;
	}
}
