package com.wwaypoints.client.screen;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class SettingsTopControlsFactory {
	private SettingsTopControlsFactory() {
	}

	static UiTextureButton detachedCloseButton(int frameRight, int frameTop, Supplier<ResourceLocation> closeIcon, Runnable onClose) {
		int closeSize = 14;
		return new UiTextureButton(
			frameRight - closeSize - 6,
			frameTop + 5,
			closeSize,
			closeSize,
			Component.literal("Close label editor"),
			closeIcon,
			10,
			0,
			onClose
		);
	}

	static TopButtons topButtons(
		int frameRight,
		int frameTop,
		boolean windowedMode,
		SettingsScreen.Page page,
		Supplier<ResourceLocation> closeIcon,
		Supplier<ResourceLocation> expandIcon,
		Supplier<ResourceLocation> resetIcon,
		Runnable onClose,
		Runnable onToggleWindowed,
		Runnable onResetPage
	) {
		int topBtnSize = 14;
		int topBtnY = frameTop + 5;
		int topBtnGap = 3;
		int topBtnPad = 0;
		int closeBtnX = frameRight - topBtnSize - 6;
		UiTextureButton closeBtn = new UiTextureButton(
			closeBtnX, topBtnY, topBtnSize, topBtnSize,
			Component.literal("Close settings"),
			closeIcon, 10, topBtnPad, onClose
		);
		int expandBtnX = closeBtnX - topBtnSize - topBtnGap;
		UiTextureButton expandBtn = new UiTextureButton(
			expandBtnX, topBtnY, topBtnSize, topBtnSize,
			Component.literal(windowedMode ? "Expand to fullscreen" : "Shrink to window"),
			expandIcon,
			10, topBtnPad, onToggleWindowed
		);
		int resetPageBtnX = expandBtnX - topBtnSize - topBtnGap;
		UiTextureButton resetPageBtn = new UiTextureButton(
			resetPageBtnX, topBtnY, topBtnSize, topBtnSize,
			Component.literal("Reset page to defaults"),
			resetIcon, 10, topBtnPad, onResetPage
		);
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
}







