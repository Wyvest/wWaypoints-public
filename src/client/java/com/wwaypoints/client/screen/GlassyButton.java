package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class GlassyButton extends AbstractWidget {
	private final Runnable onPress;

	public GlassyButton(int x, int y, int w, int h, Component message, Runnable onPress) {
		super(x, y, w, h, message != null ? message : Component.empty());
		this.onPress = onPress;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			if (onPress != null) {
				onPress.run();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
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
			border = GlassyTheme.CONTROL_BORDER;
		} else if (isHovered) {
			bg = GlassyTheme.CONTROL_BG_HOVER;
			border = GlassyTheme.CONTROL_BORDER_HOVER;
		} else {
			bg = GlassyTheme.CONTROL_BG;
			border = GlassyTheme.CONTROL_BORDER;
		}

		guiGraphics.fill(x, y, x + w, y + h, bg);
		guiGraphics.renderOutline(x, y, w, h, border);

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
