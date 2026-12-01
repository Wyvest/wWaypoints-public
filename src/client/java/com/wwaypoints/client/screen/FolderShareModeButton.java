package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.function.BooleanSupplier;

/** One of the paired Send/Share choices shown before choosing folder recipients. */
final class FolderShareModeButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final String description;
	private final Identifier icon;
	private final BooleanSupplier selected;
	private final Runnable onPress;
	private boolean pressedVisual;

	FolderShareModeButton(int x, int y, int width, int height, String title, String description,
		Identifier icon, BooleanSupplier selected, Runnable onPress) {
		super(x, y, width, height, Component.literal(title));
		this.description = description;
		this.icon = icon;
		this.selected = selected;
		this.onPress = onPress;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && event.button() == 0 && active && visible && isMouseOver(event.x(), event.y())) {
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
		boolean chosen = selected != null && selected.getAsBoolean();
		int background = !active ? UiTheme.controlBgDisabled()
			: pressedVisual && isHovered ? 0x963A526F
			: chosen ? 0x75304458
			: isHovered ? UiTheme.controlBgHover() : UiTheme.controlBg();
		int border = !active ? UiTheme.controlBorder()
			: chosen ? 0xFF78B8FF
			: isHovered ? UiTheme.controlBorderHover() : UiTheme.controlBorder();
		graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(
			graphics, getX(), getY(), getWidth(), getHeight(), border);
		graphics.hLine(getX() + 1, getX() + getWidth() - 2, getY() + 1, 0x16FFFFFF);

		int iconSize = 16;
		int iconX = getX() + 12;
		int iconY = getY() + (getHeight() - iconSize) / 2;
		int tint = !active ? UiTheme.textSubtle() : chosen ? 0xFF8FCBFF : UiTheme.textMuted();
		WaypointListRenderUtil.blitTintedScaledIcon(
			graphics, icon, iconX, iconY, iconSize, iconSize, 16, tint);

		var font = net.minecraft.client.Minecraft.getInstance().font;
		int textX = iconX + iconSize + 10;
		int maxWidth = Math.max(0, getX() + getWidth() - textX - 8);
		String title = font.plainSubstrByWidth(getMessage().getString(), maxWidth);
		String detail = font.plainSubstrByWidth(description, maxWidth);
		graphics.drawString(font, title, textX, getY() + 10, active ? UiTheme.text() : UiTheme.textSubtle(), false);
		graphics.drawString(font, detail, textX, getY() + 27, active ? UiTheme.textMuted() : UiTheme.textSubtle(), false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
		output.add(NarratedElementType.USAGE, Component.literal(description));
	}
}
