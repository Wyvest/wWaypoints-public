package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Keeps conditional rendering, input and narration in agreement without changing scroll geometry. */
final class SettingsRevertButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
    private final AbstractWidget owner;
    private final DefaultSetting setting;
    private float hoverProgress;

    SettingsRevertButton(AbstractWidget owner, DefaultSetting setting, String label, int x, int y) {
        super(x, y, 18, 18,
            Component.literal("Revert " + label + " to default"));
        this.owner = owner;
        this.setting = setting;
    }

    private boolean shown() { return visible && WidgetVisibility.get(owner) && setting.differsFromDefault(); }

    @Override public boolean isMouseOver(double x, double y) {
        return shown() && super.isMouseOver(x, y);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event != null && active && owner.active && isMouseOver(event.x(), event.y()) && event.button() == 0) {
            SettingsComposerChangeCoordinator.beginUndoTransactionForActiveScreen();
            setting.revertToDefault();
            return true;
        }
        return false;
    }

    @Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        active = owner.active && shown();
        if (!shown()) { setFocused(false); return; }
        boolean hovered = active && (isMouseOver(mouseX, mouseY) || isFocused());
        hoverProgress = UiAnimations.enabled() ? net.minecraft.util.Mth.lerp(0.35F, hoverProgress, hovered ? 1F : 0F) : (hovered ? 1F : 0F);
        int padding = Math.round(3 * hoverProgress);
        int iconX = getX() + 4;
        int iconY = getY() + 4;
        if (padding > 0) {
            int alpha = Math.round(48 * hoverProgress);
            UiRenderUtil.fillRounded(graphics, iconX - padding, iconY - padding,
                iconX + 10 + padding, iconY + 10 + padding, (alpha << 24) | 0xFFFFFF);
        }
        com.wwaypoints.client.compat.GuiCompat.blit(graphics, ComposerResetButton.RESET_ICON,
            iconX, iconY, 0F, 0F, 10, 10, 10, 10,
            !active ? UiTheme.TEXT_SUBTLE : hovered ? 0xFFFFFFFF : UiTheme.TEXT_MUTED);
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event != null && isFocused() && active && owner.active && shown()
            && (event.key() == 257 || event.key() == 32 || event.key() == 335)) {
            SettingsComposerChangeCoordinator.beginUndoTransactionForActiveScreen();
            setting.revertToDefault();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        if (shown()) defaultButtonNarrationText(output);
    }
}
