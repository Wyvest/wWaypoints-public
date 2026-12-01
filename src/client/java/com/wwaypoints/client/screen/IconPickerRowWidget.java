package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointIcons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

final class IconPickerRowWidget extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final Runnable onClick;
	private final Supplier<String> iconId;
	private boolean pressedVisual;

	IconPickerRowWidget(
		int x,
		int y,
		int width,
		int height,
		Component message,
		Runnable onClick,
		Supplier<String> iconId
	) {
		super(x, y, width, height, message != null ? message : Component.empty());
		this.onClick = onClick;
		this.iconId = iconId != null ? iconId : () -> "";
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressedVisual = true;
			if (onClick != null) {
				onClick.run();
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
	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int width = getWidth();
		int height = getHeight();
		UiStyle.drawRowBackground(guiGraphics, x, y, width, height, isHovered, pressedVisual, active);

		int segmentWidth = 26;
		int segmentX = x + width - segmentWidth;
		guiGraphics.fill(segmentX, y, x + width, y + height, 0x18000000);
		guiGraphics.fill(segmentX + 1, y + 1, x + width - 1, y + 2, 0x18FFFFFF);
		UiStyle.drawDropdownCaret(guiGraphics, segmentX, y, segmentWidth, height, active);

		int iconX = x + 10;
		int iconY = y + (height - 16) / 2;
		try {
			WaypointIcons.renderIcon(guiGraphics, iconId.get(), iconX, iconY);
		} catch (Exception ignored) {
		}

		var font = Minecraft.getInstance().font;
		int textX = iconX + 24;
		int textWidth = Math.max(0, segmentX - 8 - textX);
		String raw = getMessage() != null ? getMessage().getString() : "";
		String trimmed = ellipsize(raw, textWidth);
		int textY = y + Math.max(0, (height - font.lineHeight) / 2) - 1;
		guiGraphics.drawString(font, Component.literal(trimmed), textX, textY, active ? UiTheme.text() : UiTheme.textSubtle(), false);
	}

	private static String ellipsize(String text, int maxWidth) {
		String value = text != null ? text : "";
		var font = Minecraft.getInstance().font;
		if (font.width(value) <= maxWidth) {
			return value;
		}
		String ellipsis = "...";
		return maxWidth > font.width(ellipsis)
			? font.plainSubstrByWidth(value, maxWidth - font.width(ellipsis)) + ellipsis
			: "";
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
	}
}
