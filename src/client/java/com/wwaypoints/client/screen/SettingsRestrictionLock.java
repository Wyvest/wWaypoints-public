package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Informational only: the associated switch remains disabled by policy. */
final class SettingsRestrictionLock extends com.wwaypoints.client.compat.CompatAbstractWidget {
    private final AbstractWidget owner;
    private final SettingsServerRestriction policy;
    private static final net.minecraft.resources.Identifier ICON =
        com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/lock.png");

    SettingsRestrictionLock(AbstractWidget owner, SettingsServerRestriction policy) {
        super(owner.getX() + 3 + (UiToggle.knobSize(owner.getHeight()) - 16) / 2, owner.getY() + (owner.getHeight() - 16) / 2,
            16, 16, Component.literal(SettingsServerRestriction.LABEL));
        this.owner = owner;
        this.policy = policy;
    }

    private boolean shown() { return visible && WidgetVisibility.get(owner) && SettingsServerRestriction.restricted(policy); }

    @Override public boolean isMouseOver(double x, double y) {
        return shown() && super.isMouseOver(x, y);
    }

    @Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!shown()) { setFocused(false); return; }
        // Dark ink over the off-position thumb gives the existing asset a cutout appearance.
        com.wwaypoints.client.compat.GuiCompat.blit(graphics, ICON, getX(), getY(), 0F, 0F,
            16, 16, 16, 16, 0xFF101010);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        return false;
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        if (shown()) defaultButtonNarrationText(output);
    }
}
