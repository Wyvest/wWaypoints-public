package com.wwaypoints.client.screen;

/**
 * Colors of the classic wWaypoints screens. They always keep the wWaypoints palette; the
 * Match OneClient theme uses OneConfig's own UI kit instead of recoloring these screens.
 */
public final class UiTheme {
	private UiTheme() {}

	private static int color(Role role) {
		return role.original;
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
