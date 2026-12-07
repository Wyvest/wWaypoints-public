package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class ApplyToAllButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final Runnable onPress;
	private final Identifier icon;
	private boolean pressedVisual;

	ApplyToAllButton(int x, int y, int width, int height, Component message, Runnable onPress, Identifier icon) {
		super(x, y, width, height, message != null ? message : Component.empty());
		this.onPress = onPress;
		this.icon = icon;
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (!UiKeyActivation.canActivate(this, event) || onPress == null) return super.keyPressed(event);
		onPress.run();
		return true;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressedVisual = true;
			if (onPress != null) {
				onPress.run();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) {
			pressedVisual = false;
		}
		return super.mouseReleased(event);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();
		int bg;
		int border;
		int textColor;
		if (!active) {
			bg = 0x60404040;
			border = UiTheme.CONTROL_BORDER;
			textColor = UiTheme.TEXT_SUBTLE;
		} else if (pressedVisual && isHovered) {
			bg = 0xA03A3A3A;
			border = 0x70FFFFFF;
			textColor = 0xFFFFFFFF;
		} else if (isHovered || isFocused()) {
			bg = 0x8A404040;
			border = 0x70FFFFFF;
			textColor = 0xFFFFFFFF;
		} else {
			bg = 0x70303030;
			border = 0x45FFFFFF;
			textColor = 0xFFFFFFFF;
		}
		graphics.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, w, h, border);
		graphics.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);

		Font font = Minecraft.getInstance().font;
		String label = getMessage() != null ? getMessage().getString() : "";
		int iconSize = 16;
		int gap = 7;
		int maxLabelW = Math.max(0, w - 18 - iconSize - gap);
		String ellipsis = "...";
		if (font.width(label) > maxLabelW && maxLabelW > font.width(ellipsis)) {
			label = font.plainSubstrByWidth(label, maxLabelW - font.width(ellipsis)) + ellipsis;
		}
		int labelW = font.width(label);
		int groupW = iconSize + gap + labelW;
		int iconX = x + Math.max(7, (w - groupW) / 2);
		int iconY = y + Math.max(0, (h - iconSize) / 2);
		if (icon != null) {
			com.wwaypoints.client.compat.GuiCompat.blit(graphics, icon, iconX, iconY, 0.0f, 0.0f, iconSize, iconSize, iconSize, iconSize, textColor);
		}
		graphics.drawString(font, Component.literal(label), iconX + iconSize + gap,
			UiRenderUtil.centeredTextY(y, h, font.lineHeight), textColor, false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
		narrationElementOutput.add(NarratedElementType.TITLE, getMessage());
	}
}
