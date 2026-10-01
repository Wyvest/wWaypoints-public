package com.wwaypoints.client.screen;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class SettingsTopControlsFactory {
	static final int HEADER_HEIGHT = 28;
	private static final int TOP_BUTTON_SIZE = 18;
	private static final int TOP_ICON_SIZE = 16;
	private static final Identifier WORLD_MAP_CLOSE_ICON = icon("world_map_close.png");
	private static final Identifier WORLD_MAP_EXPAND_WINDOWED_ICON = icon("world_map_expand_windowed.png");
	private static final Identifier WORLD_MAP_EXPAND_MAXIMIZED_ICON = icon("world_map_expand_maximized.png");

	private SettingsTopControlsFactory() {
	}

	static Identifier closeIcon() {
		return WORLD_MAP_CLOSE_ICON;
	}

	static Identifier expandIcon(boolean windowedMode) {
		return windowedMode ? WORLD_MAP_EXPAND_WINDOWED_ICON : WORLD_MAP_EXPAND_MAXIMIZED_ICON;
	}

	static UiTextureButton detachedCloseButton(int frameRight, int frameTop, Supplier<Identifier> closeIcon, Runnable onClose) {
		return new UiTextureButton(
			frameRight - TOP_BUTTON_SIZE - 6,
			frameTop + 5,
			TOP_BUTTON_SIZE,
			TOP_BUTTON_SIZE,
			Component.literal("Close label editor"),
			closeIcon,
			TOP_ICON_SIZE,
			0,
			onClose
		).withStrongChrome();
	}

	static TopButtons topButtons(
		int frameRight,
		int frameTop,
		boolean windowedMode,
		SettingsScreen.Page page,
		Supplier<Identifier> closeIcon,
		Supplier<Identifier> expandIcon,
		Supplier<Identifier> resetIcon,
		Runnable onClose,
		Runnable onToggleWindowed,
		Runnable onResetPage
	) {
		int topBtnSize = TOP_BUTTON_SIZE;
		int topBtnY = frameTop + 5;
		int topBtnGap = 3;
		int topBtnPad = 0;
		int closeBtnX = frameRight - topBtnSize - 6;
		UiTextureButton closeBtn = new UiTextureButton(
			closeBtnX, topBtnY, topBtnSize, topBtnSize,
			Component.literal("Close settings"),
			closeIcon, TOP_ICON_SIZE, topBtnPad, onClose
		).withStrongChrome();
		int expandBtnX = closeBtnX - topBtnSize - topBtnGap;
		UiTextureButton expandBtn = new UiTextureButton(
			expandBtnX, topBtnY, topBtnSize, topBtnSize,
			Component.literal(windowedMode ? "Expand to fullscreen" : "Shrink to window"),
			expandIcon,
			TOP_ICON_SIZE, topBtnPad, onToggleWindowed
		).withStrongChrome();
		int resetPageBtnX = expandBtnX - topBtnSize - topBtnGap;
		UiTextureButton resetPageBtn = new UiTextureButton(
			resetPageBtnX, topBtnY, topBtnSize, topBtnSize,
			Component.literal("Reset page to defaults"),
			resetIcon, 14, topBtnPad, onResetPage
		).withStrongChrome();
		if (page == null || page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || page == SettingsScreen.Page.SHARING) {
			resetPageBtn.active = false;
		}
		String expandTip = windowedMode ? "Expand to fullscreen" : "Shrink to window";
		String resetTip = page == null
			? "External settings pages handle their own reset actions."
			: page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
			? "Use the local reset buttons in Waypoint Presets."
			: page == SettingsScreen.Page.SHARING
			? "Patreon account state is managed by the backend."
			: page == SettingsScreen.Page.DEV
			? "Reset session previews to the real account and backend policy"
			: "Reset current page settings to defaults";
		return new TopButtons(closeBtn, expandBtn, resetPageBtn, "Close settings", expandTip, resetTip);
	}

	record TopButtons(
		UiTextureButton closeButton,
		UiTextureButton expandButton,
		UiTextureButton resetPageButton,
		String closeTip,
		String expandTip,
		String resetTip
	) {
	}

	private static Identifier icon(String fileName) {
		return com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/" + fileName);
	}
}







