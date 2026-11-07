package com.wwaypoints.client.screen;

public final class UiTheme {
	private UiTheme() {
	}

	public static final int OVERLAY_DIM = 0x8C000000;

	public static final int PANEL_BG = 0xB0101010;
	public static final int POPUP_PANEL_BG = 0xF0101010;
	public static final int POPUP_PANEL_SHADOW = 0xD00B0D10;
	public static final int PANEL_HEADER_BG = 0x80202020;
	public static final int POPUP_HEADER_BG = 0xF0202020;
	public static final int PANEL_BORDER = 0x30FFFFFF;
	public static final int PANEL_BORDER_STRONG = 0x55FFFFFF;

	public static final int ROW_HOVER_BG = 0x1FFFFFFF;
	public static final int ROW_SELECTED_BG = 0x22335368;
	public static final int ROW_SELECTED_STRIP = 0xFF4C9AFF;

	public static final int TEXT = 0xFFEAEAEA;
	public static final int TEXT_MUTED = 0xFFBFC7D0;
	public static final int TEXT_SUBTLE = 0xFF8FA0B3;

	public static final int ACCENT = 0xFF4C9AFF;
	public static final int ACCENT_DIM = 0x804C9AFF;

	public static final int CONTROL_BG = 0x40181818;
	public static final int CONTROL_BG_HOVER = 0x50222222;
	public static final int CONTROL_BG_DISABLED = 0x20101010;
	public static final int CONTROL_BORDER = PANEL_BORDER;
	public static final int CONTROL_BORDER_HOVER = PANEL_BORDER_STRONG;

	// Higher contrast controls (used where the UI needs more obvious click targets, e.g. Waypoints screen).
	public static final int CONTROL_BG_STRONG = 0x70303030;
	public static final int CONTROL_BG_STRONG_HOVER = 0x8A404040;
	public static final int CONTROL_BG_STRONG_PRESSED = 0xA03A3A3A;
	public static final int CONTROL_BORDER_STRONG = PANEL_BORDER_STRONG;
	public static final int CONTROL_BORDER_STRONG_HOVER = 0x80FFFFFF;

	// Solid surfaces reuse the existing neutral control palette.
	public static final int INPUT_BG = CONTROL_BG_HOVER | 0xFF000000;
	public static final int INPUT_BG_FOCUSED = CONTROL_BG_STRONG | 0xFF000000;
	public static final int COMMAND_BG = CONTROL_BG | 0xFF000000;
	public static final int COMMAND_BG_HOVER = CONTROL_BG_HOVER | 0xFF000000;
	public static final int COMMAND_BG_PRESSED = PANEL_HEADER_BG | 0xFF000000;
	public static final int COMMAND_PRIMARY_BG = CONTROL_BG_STRONG | 0xFF000000;
	public static final int COMMAND_PRIMARY_BG_HOVER = CONTROL_BG_STRONG_HOVER | 0xFF000000;
	public static final int COMMAND_PRIMARY_BG_PRESSED = CONTROL_BG_STRONG_PRESSED | 0xFF000000;
}
