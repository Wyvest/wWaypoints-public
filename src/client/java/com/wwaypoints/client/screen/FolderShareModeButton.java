package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.BooleanSupplier;

/** One of the paired Send/Share choices shown before choosing folder recipients. */
final class FolderShareModeButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private static final int TEXT_INSET = 38;
	private final String description;
	private final Identifier icon;
	private final BooleanSupplier selected;
	private final Runnable onPress;
	private final boolean sharingChoice;
	private final int descriptionRows;
	private final List<FormattedCharSequence> detail;
	private boolean pressedVisual;

	FolderShareModeButton(int x, int y, int width, int height, boolean sharingChoice, String description,
		List<FormattedCharSequence> detail, int descriptionRows, Identifier icon, BooleanSupplier selected, Runnable onPress) {
		super(x, y, width, height, Component.literal(sharingChoice ? "Share" : "Send"));
		this.sharingChoice = sharingChoice;
		this.description = description;
		this.detail = detail;
		this.descriptionRows = descriptionRows;
		this.icon = icon;
		this.selected = selected;
		this.onPress = onPress;
	}

	boolean sharingChoice() { return sharingChoice; }

	static int textWidth(int width) { return Math.max(1, width - TEXT_INSET - 8); }

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (UiKeyActivation.canActivate(this, event)) {
			if (onPress != null) onPress.run();
			return true;
		}
		return super.keyPressed(event);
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
		int background = !active ? UiTheme.CONTROL_BG_DISABLED
			: pressedVisual && isHovered ? 0x963A526F
			: chosen ? 0x75304458
			: isHovered ? UiTheme.CONTROL_BG_HOVER : UiTheme.CONTROL_BG;
		int border = !active ? UiTheme.CONTROL_BORDER
			: isFocused() ? UiTheme.TEXT
			: chosen ? 0xFF78B8FF
			: isHovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER;
		graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(
			graphics, getX(), getY(), getWidth(), getHeight(), border);
		graphics.hLine(getX() + 1, getX() + getWidth() - 2, getY() + 1, 0x16FFFFFF);

		int iconSize = 16;
		int iconX = getX() + 12;
		int iconY = getY() + (getHeight() - iconSize) / 2;
		int tint = !active ? UiTheme.TEXT_SUBTLE : chosen ? 0xFF8FCBFF : UiTheme.TEXT_MUTED;
		WaypointListRenderUtil.blitTintedScaledIcon(
			graphics, icon, iconX, iconY, iconSize, iconSize, 16, tint);

		var font = net.minecraft.client.Minecraft.getInstance().font;
		int textX = getX() + TEXT_INSET;
		int lineStep = font.lineHeight + 3;
		int titleY = UiRenderUtil.centeredTextY(getY(), getHeight(), font.lineHeight + lineStep * descriptionRows);
		graphics.drawString(font, getMessage(), textX, titleY, active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);
		for (int line = 0; line < Math.min(descriptionRows, detail.size()); line++) {
			graphics.drawString(font, detail.get(line), textX, titleY + (line + 1) * lineStep,
				active ? UiTheme.TEXT_MUTED : UiTheme.TEXT_SUBTLE, false);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
		output.add(NarratedElementType.USAGE, Component.literal(description));
	}
}
