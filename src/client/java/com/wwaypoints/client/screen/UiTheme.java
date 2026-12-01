package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.compat.OneConfigThemeBridge;

public final class UiTheme {
	private static OneConfigThemeBridge.Palette activePalette;
	private static int[] oneClientColors;

	private UiTheme() {}

	public static void refresh() {
		var config = WaypointsClient.getConfig();
		var palette = config != null && config.matchOneClientTheme ? OneConfigThemeBridge.colors() : null;
		if (palette == activePalette) return;
		activePalette = palette;
		oneClientColors = palette == null ? null : mappedColors(palette);
	}

	static boolean followsOneClient() {
		return oneClientColors != null;
	}

	static int controlThumb(int original) {
		return activePalette == null ? original : activePalette.thumb();
	}

	static int themedColor(int original, int themed) {
		return followsOneClient() ? themed : original;
	}

	private static int color(Role role) {
		int[] colors = oneClientColors;
		return colors == null ? role.original : colors[role.ordinal()];
	}

	public static int overlayDim() { return color(Role.OVERLAY_DIM); }
	public static int panelBg() { return color(Role.PANEL_BG); }
	public static int popupPanelBg() { return color(Role.POPUP_PANEL_BG); }
	public static int popupPanelShadow() { return color(Role.POPUP_PANEL_SHADOW); }
	public static int panelHeaderBg() { return color(Role.PANEL_HEADER_BG); }
	public static int popupHeaderBg() { return color(Role.POPUP_HEADER_BG); }
	public static int panelBorder() { return color(Role.PANEL_BORDER); }
	public static int panelBorderStrong() { return color(Role.PANEL_BORDER_STRONG); }
	public static int rowHoverBg() { return color(Role.ROW_HOVER_BG); }
	public static int rowSelectedBg() { return color(Role.ROW_SELECTED_BG); }
	public static int rowSelectedStrip() { return color(Role.ROW_SELECTED_STRIP); }
	public static int text() { return color(Role.TEXT); }
	public static int textMuted() { return color(Role.TEXT_MUTED); }
	public static int textSubtle() { return color(Role.TEXT_SUBTLE); }
	public static int accent() { return color(Role.ACCENT); }
	public static int accentDim() { return color(Role.ACCENT_DIM); }
	public static int controlBg() { return color(Role.CONTROL_BG); }
	public static int controlBgHover() { return color(Role.CONTROL_BG_HOVER); }
	public static int controlBgDisabled() { return color(Role.CONTROL_BG_DISABLED); }
	public static int controlBorder() { return color(Role.CONTROL_BORDER); }
	public static int controlBorderHover() { return color(Role.CONTROL_BORDER_HOVER); }
	public static int controlBgStrong() { return color(Role.CONTROL_BG_STRONG); }
	public static int controlBgStrongHover() { return color(Role.CONTROL_BG_STRONG_HOVER); }
	public static int controlBgStrongPressed() { return color(Role.CONTROL_BG_STRONG_PRESSED); }
	public static int controlBorderStrong() { return color(Role.CONTROL_BORDER_STRONG); }
	public static int controlBorderStrongHover() { return color(Role.CONTROL_BORDER_STRONG_HOVER); }
	public static int inputBg() { return color(Role.INPUT_BG); }
	public static int inputBgFocused() { return color(Role.INPUT_BG_FOCUSED); }
	public static int commandBg() { return color(Role.COMMAND_BG); }
	public static int commandBgHover() { return color(Role.COMMAND_BG_HOVER); }
	public static int commandBgPressed() { return color(Role.COMMAND_BG_PRESSED); }
	public static int commandPrimaryBg() { return color(Role.COMMAND_PRIMARY_BG); }
	public static int commandPrimaryBgHover() { return color(Role.COMMAND_PRIMARY_BG_HOVER); }
	public static int commandPrimaryBgPressed() { return color(Role.COMMAND_PRIMARY_BG_PRESSED); }

	private static int[] mappedColors(OneConfigThemeBridge.Palette palette) {
		int[] colors = new int[Role.values().length];
		int hover = palette.light() ? 0xFF000000 : 0xFFFFFFFF;
		int controlHover = UiRenderUtil.argbLerp(palette.control(), hover, 0.08f);
		int controlPressed = UiRenderUtil.argbLerp(palette.control(), hover, 0.14f);
		for (Role role : Role.values()) {
			colors[role.ordinal()] = switch (role) {
				case OVERLAY_DIM -> palette.scrim();
				case PANEL_BG -> palette.page();
				case POPUP_PANEL_BG, POPUP_HEADER_BG -> palette.popup();
				case POPUP_PANEL_SHADOW -> palette.shadowEnabled() ? palette.shadow() : 0;
				case PANEL_HEADER_BG -> palette.sidebar();
				case PANEL_BORDER, CONTROL_BORDER, CONTROL_BORDER_STRONG -> palette.border();
				case PANEL_BORDER_STRONG, CONTROL_BORDER_HOVER -> UiRenderUtil.argbLerp(palette.border(), palette.text(), 0.25f);
				case CONTROL_BORDER_STRONG_HOVER -> palette.accent();
				case ROW_HOVER_BG -> (hover & 0xFFFFFF) | 0x14000000;
				case ROW_SELECTED_BG -> (palette.accent() & 0xFFFFFF) | 0x29000000;
				case ROW_SELECTED_STRIP, ACCENT -> palette.accent();
				case TEXT -> palette.text();
				case TEXT_MUTED, TEXT_SUBTLE -> palette.muted();
				case ACCENT_DIM -> (palette.accent() & 0xFFFFFF) | 0x80000000;
				case CONTROL_BG, INPUT_BG, COMMAND_BG -> palette.control();
				case CONTROL_BG_HOVER, CONTROL_BG_STRONG_HOVER, COMMAND_BG_HOVER, COMMAND_PRIMARY_BG_HOVER -> controlHover;
				case CONTROL_BG_DISABLED -> UiRenderUtil.argbLerp(palette.control(), palette.page(), 0.5f);
				case CONTROL_BG_STRONG, COMMAND_PRIMARY_BG -> palette.card();
				case CONTROL_BG_STRONG_PRESSED, COMMAND_BG_PRESSED, COMMAND_PRIMARY_BG_PRESSED -> controlPressed;
				case INPUT_BG_FOCUSED -> UiRenderUtil.argbLerp(palette.control(), palette.accent(), 0.12f);
			};
		}
		return colors;
	}

	private enum Role {
		OVERLAY_DIM(0x8C000000),
		PANEL_BG(0xB0101010),
		POPUP_PANEL_BG(0xF0101010),
		POPUP_PANEL_SHADOW(0xD00B0D10),
		PANEL_HEADER_BG(0x80202020),
		POPUP_HEADER_BG(0xF0202020),
		PANEL_BORDER(0x30FFFFFF),
		PANEL_BORDER_STRONG(0x55FFFFFF),
		ROW_HOVER_BG(0x1FFFFFFF),
		ROW_SELECTED_BG(0x22335368),
		ROW_SELECTED_STRIP(0xFF4C9AFF),
		TEXT(0xFFEAEAEA),
		TEXT_MUTED(0xFFBFC7D0),
		TEXT_SUBTLE(0xFF8FA0B3),
		ACCENT(0xFF4C9AFF),
		ACCENT_DIM(0x804C9AFF),
		CONTROL_BG(0x40181818),
		CONTROL_BG_HOVER(0x50222222),
		CONTROL_BG_DISABLED(0x20101010),
		CONTROL_BORDER(0x30FFFFFF),
		CONTROL_BORDER_HOVER(0x55FFFFFF),
		CONTROL_BG_STRONG(0x70303030),
		CONTROL_BG_STRONG_HOVER(0x8A404040),
		CONTROL_BG_STRONG_PRESSED(0xA03A3A3A),
		CONTROL_BORDER_STRONG(0x55FFFFFF),
		CONTROL_BORDER_STRONG_HOVER(0x80FFFFFF),
		INPUT_BG(0xFF222222),
		INPUT_BG_FOCUSED(0xFF303030),
		COMMAND_BG(0xFF181818),
		COMMAND_BG_HOVER(0xFF222222),
		COMMAND_BG_PRESSED(0xFF202020),
		COMMAND_PRIMARY_BG(0xFF303030),
		COMMAND_PRIMARY_BG_HOVER(0xFF404040),
		COMMAND_PRIMARY_BG_PRESSED(0xFF3A3A3A);

		private final int original;

		Role(int original) {
			this.original = original;
		}
	}
}
