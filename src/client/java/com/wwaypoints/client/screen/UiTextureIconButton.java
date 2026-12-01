package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Compact texture-backed action button with an accessible label. */
final class UiTextureIconButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final Runnable onPress;
	private final Identifier icon;
	private final int iconColor;
	private final UiButton.Style style;
	private boolean pressedVisual;

	UiTextureIconButton(int x, int y, int width, int height, Component label, Runnable onPress,
		Identifier icon, int iconColor, UiButton.Style style) {
		super(x, y, width, height, label);
		this.onPress = onPress;
		this.icon = icon;
		this.iconColor = iconColor;
		this.style = style == null ? UiButton.Style.DEFAULT : style;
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
		int background = switch (style) {
			case DANGER -> hover ? 0x90482028 : 0x70351A20;
			case PRIMARY -> hover ? 0x803A5A86 : 0x60304058;
			default -> hover ? UiTheme.controlBgHover() : UiTheme.controlBg();
		};
		int border = switch (style) {
			case DANGER -> hover ? 0xFFFF5964 : 0xCCEB4451;
			case PRIMARY -> hover ? 0xFF69B0FF : 0xA04C9AFF;
			default -> hover ? UiTheme.controlBorderHover() : UiTheme.controlBorder();
		};
		if (!active) {
			background = UiTheme.controlBgDisabled();
			border = UiTheme.controlBorder();
		} else if (pressedVisual && isHovered) {
			background = 0x90302024;
		}
		graphics.fill(x, y, x + width, y + height, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
		if (icon != null) {
			int color = active ? iconColor : UiTheme.textSubtle();
			com.wwaypoints.client.compat.GuiCompat.blit(graphics, icon,
				x + (width - 16) / 2, y + (height - 16) / 2,
				0.0F, 0.0F, 16, 16, 16, 16, color);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}
}
