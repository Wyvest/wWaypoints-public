package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Large two-line selection card used by the receive-policy editor. */
final class SharingPolicyModeButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final Runnable onPress;
	private final Component description;
	private final Identifier icon;
	private final boolean selected;
	private boolean pressedVisual;

	SharingPolicyModeButton(int x, int y, int width, int height, Component title, Component description,
		Identifier icon, boolean selected, Runnable onPress) {
		super(x, y, width, height, title);
		this.description = description;
		this.icon = icon;
		this.selected = selected;
		this.onPress = onPress;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressedVisual = true;
			if (onPress != null) onPress.run();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (UiKeyActivation.canActivate(this, event)) {
			if (onPress != null) onPress.run();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) pressedVisual = false;
		return super.mouseReleased(event);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = getX();
		int y = getY();
		int width = getWidth();
		int height = getHeight();
		boolean hover = active && isHovered;
		int background = selected ? (hover ? 0x9A1D3B5B : 0x80162E49) : (hover ? 0x7020272E : 0x50171C21);
		if (!active) background = selected ? 0x50192A3A : UiTheme.CONTROL_BG_DISABLED;
		if (pressedVisual && hover) background = selected ? 0xA521466A : 0x80303840;
		int border = selected ? 0xFF4C9AFF : (hover ? 0x805F6E7D : 0x50505A64);
		graphics.fill(x, y, x + width, y + height, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
		graphics.hLine(x + 1, x + width - 2, y + 1, selected ? 0x204C9AFF : 0x12FFFFFF);

		int iconColor = active ? (selected ? UiTheme.ACCENT : 0xFFB6C1CE) : UiTheme.TEXT_SUBTLE;
		if (icon != null) {
			com.wwaypoints.client.compat.GuiCompat.blit(graphics, icon, x + 15, y + (height - 16) / 2,
				0.0F, 0.0F, 16, 16, 16, 16, iconColor);
		}
		var font = Minecraft.getInstance().font;
		int textX = x + 42;
		int maxWidth = Math.max(8, x + width - 10 - textX);
		int lineStep = font.lineHeight + 7;
		int textY = UiRenderUtil.centeredTextY(y, height, font.lineHeight + lineStep);
		graphics.drawString(font, fit(font, getMessage().getString(), maxWidth), textX, textY,
			active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);
		graphics.drawString(font, fit(font, description.getString(), maxWidth), textX, textY + lineStep,
			active ? UiTheme.TEXT_MUTED : UiTheme.TEXT_SUBTLE, false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
		output.add(NarratedElementType.HINT, description);
	}

	private static Component fit(net.minecraft.client.gui.Font font, String value, int width) {
		if (font.width(value) <= width) return Component.literal(value);
		String ellipsis = "…";
		return Component.literal(font.plainSubstrByWidth(value, Math.max(0, width - font.width(ellipsis))) + ellipsis);
	}
}
