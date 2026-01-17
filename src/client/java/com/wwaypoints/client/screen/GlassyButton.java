package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class GlassyButton extends AbstractWidget {
	private final Runnable onPress;
	private final boolean strong;
	private boolean pressedVisual;

	public GlassyButton(int x, int y, int w, int h, Component message, Runnable onPress) {
		this(x, y, w, h, message, onPress, false);
	}

	public GlassyButton(int x, int y, int w, int h, Component message, Runnable onPress, boolean strong) {
		super(x, y, w, h, message != null ? message : Component.empty());
		this.onPress = onPress;
		this.strong = strong;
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
	protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		int bg;
		int border;
		if (!active) {
			bg = GlassyTheme.CONTROL_BG_DISABLED;
			border = strong ? GlassyTheme.CONTROL_BORDER_STRONG : GlassyTheme.CONTROL_BORDER;
		} else if (pressedVisual && isHovered) {
			bg = strong ? GlassyTheme.CONTROL_BG_STRONG_PRESSED : 0x60202020;
			border = strong ? GlassyTheme.CONTROL_BORDER_STRONG_HOVER : GlassyTheme.CONTROL_BORDER_HOVER;
		} else if (isHovered) {
			bg = strong ? GlassyTheme.CONTROL_BG_STRONG_HOVER : GlassyTheme.CONTROL_BG_HOVER;
			border = strong ? GlassyTheme.CONTROL_BORDER_STRONG_HOVER : GlassyTheme.CONTROL_BORDER_HOVER;
		} else {
			bg = strong ? GlassyTheme.CONTROL_BG_STRONG : GlassyTheme.CONTROL_BG;
			border = strong ? GlassyTheme.CONTROL_BORDER_STRONG : GlassyTheme.CONTROL_BORDER;
		}

		guiGraphics.fill(x, y, x + w, y + h, bg);
		guiGraphics.renderOutline(x, y, w, h, border);
		if (pressedVisual && isHovered) {
			// Subtle inner shadow for a "pressed" feel.
			guiGraphics.hLine(x + 1, x + w - 1, y + 1, 0x40000000);
			guiGraphics.vLine(x + 1, y + 1, y + h - 1, 0x40000000);
		}

		Component msg = getMessage();
		if (msg != null) {
			int color = active ? GlassyTheme.TEXT : GlassyTheme.TEXT_SUBTLE;
			var font = net.minecraft.client.Minecraft.getInstance().font;
			String s = msg.getString();
			int maxW = Math.max(0, w - 12);
			if (font.width(s) > maxW && maxW > font.width("…")) {
				s = font.plainSubstrByWidth(s, maxW - font.width("…")) + "…";
			}
			guiGraphics.drawCenteredString(font, Component.literal(s), x + w / 2, y + (h - 8) / 2, color);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
		narrationElementOutput.add(NarratedElementType.TITLE, getMessage());
	}
}
