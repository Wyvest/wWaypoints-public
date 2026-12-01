package com.wwaypoints.client.screen;

import net.minecraft.network.chat.Component;

final class SettingsMenuButtons {
    private SettingsMenuButtons() { }

    static UiTextureButton create(SettingsScreen screen, int x, int y, int height, String label, Runnable action) {
        UiTextureButton button = new UiTextureButton(x, y, 24, height, Component.literal(label),
            () -> com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/pencil2.png"), 16, 0, action).withProminentChrome();
        button.withIconTint(() -> button.active ? 0xFFFFFFFF : UiTheme.textSubtle());
        screen.putTip(button, label);
        return button;
    }
}
