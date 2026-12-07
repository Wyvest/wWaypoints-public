package com.wwaypoints.client.screen;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class SettingsTopControlsFactory {
	static final int HEADER_HEIGHT = 28;
	private static final int TOP_BUTTON_SIZE = 18;
	private static final int TOP_ICON_SIZE = 16;
	private static final Identifier WORLD_MAP_CLOSE_ICON = icon("world_map_close.png");

	private SettingsTopControlsFactory() {
	}

	static Identifier closeIcon() {
		return WORLD_MAP_CLOSE_ICON;
	}

	static UiTextureButton detachedCloseButton(int frameRight, int frameTop, Supplier<Identifier> closeIcon, Runnable onClose) {
		return new UiTextureButton(
			frameRight - TOP_BUTTON_SIZE - 6,
			frameTop + (SettingsScreenChromeRenderer.LABEL_EDITOR_HEADER_HEIGHT - TOP_BUTTON_SIZE) / 2,
			TOP_BUTTON_SIZE,
			TOP_BUTTON_SIZE,
			Component.literal("Close label editor"),
			closeIcon,
			TOP_ICON_SIZE,
			0,
			onClose
		).withStrongChrome();
	}

    static UiTextureButton closeButton(int frameRight, int frameTop, Runnable onClose) {
        return new UiTextureButton(frameRight - TOP_BUTTON_SIZE - 6, frameTop + 5,
            TOP_BUTTON_SIZE, TOP_BUTTON_SIZE, Component.literal("Close settings"),
            SettingsTopControlsFactory::closeIcon, TOP_ICON_SIZE, 0, onClose).withStrongChrome();
    }

    static UiButton backButton(int frameRight, int frameTop, Runnable onBack) {
        return new UiButton(frameRight - TOP_BUTTON_SIZE - 30, frameTop + 5,
            TOP_BUTTON_SIZE, TOP_BUTTON_SIZE, Component.literal("\u2190"), onBack, true);
    }

	private static Identifier icon(String fileName) {
		return com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/" + fileName);
	}
}







