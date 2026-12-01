package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatAbstractWidget;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Compact disclosure integrated into a settings card rather than a separate section. */
final class SettingsAdvancedDisclosure extends CompatAbstractWidget {
    private final SettingsToggleSneakDisclosure disclosure;

    SettingsAdvancedDisclosure(int x, int y, int width, int height, SettingsToggleSneakDisclosure disclosure) {
        super(x, y, width, height, Component.literal("Advanced"));
        this.disclosure = disclosure;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
            disclosure.toggle();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (UiKeyActivation.canActivate(this, event)) {
            disclosure.toggle();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int width = getWidth();
        int height = getHeight();
        if (isHovered || isFocused()) {
            graphics.fill(x, y + 1, x + width, y + height, UiTheme.controlBgHover());
        }
        var font = Minecraft.getInstance().font;
        int textY = y + (height - font.lineHeight) / 2 + 1;
        var pose = GuiCompat.pose(graphics);
        pose.pushMatrix();
        pose.translate(x + 8 + font.width("\u25B6") / 2, textY + font.lineHeight / 2);
        pose.rotate(disclosure.progress() * (float)Math.PI / 2.0F);
        graphics.drawString(font, "\u25B6", -font.width("\u25B6") / 2, -font.lineHeight / 2, UiTheme.textSubtle(), false);
        pose.popMatrix();
        graphics.drawString(font, getMessage(), x + 22, textY, UiTheme.textSubtle(), false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, Component.literal("Advanced, " + (disclosure.expanded() ? "expanded" : "collapsed")));
    }
}
