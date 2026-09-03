package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A compact icon, title, and description card used by the waypoint Create popup. */
final class WaypointCreateActionButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final Component description;
	private final ResourceLocation icon;
	private final int textureSize;
	private final Runnable onPress;
	private final boolean enchanted;
	private boolean pressed;

	WaypointCreateActionButton(
		int x,
		int y,
		int width,
		int height,
		Component title,
		Component description,
		ResourceLocation icon,
		int textureSize,
		Runnable onPress,
		boolean enchanted
	) {
		super(x, y, width, height, title);
		this.description = description != null ? description : Component.empty();
		this.icon = icon;
		this.textureSize = Math.max(1, textureSize);
		this.onPress = onPress;
		this.enchanted = enchanted;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressed = true;
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft != null) playDownSound(minecraft.getSoundManager());
			if (onPress != null) onPress.run();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) pressed = false;
		return super.mouseReleased(event);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = getX();
		int y = getY();
		int width = getWidth();
		int height = getHeight();
		boolean hovered = active && isHovered;
		int background = !active ? UiTheme.CONTROL_BG_DISABLED
			: pressed && hovered ? 0x883A5270
			: hovered ? 0x70334355
			: UiTheme.CONTROL_BG_STRONG;
		int border = !active ? UiTheme.CONTROL_BORDER
			: hovered ? 0x8069B0FF : UiTheme.CONTROL_BORDER_STRONG;

		graphics.fill(x, y, x + width, y + height, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
		graphics.hLine(x + 1, x + width - 2, y + 1, 0x16FFFFFF);
		if (hovered) graphics.fill(x, y + 1, x + 2, y + height - 1, UiTheme.ACCENT);

		int iconSize = 18;
		int iconX = x + 10;
		int iconY = y + (height - iconSize) / 2;
		int iconTint = !active ? 0xFF5E6772 : hovered ? 0xFF69B0FF : UiTheme.TEXT_MUTED;
		if (icon != null) {
			WaypointListRenderUtil.blitTintedScaledIcon(graphics, icon, iconX, iconY, iconSize, iconSize, textureSize, iconTint);
			if (enchanted && active) {
				UiIconEffects.renderEnchantmentGlint(graphics, icon, iconX, iconY, iconSize, iconSize, textureSize, 1.0F);
			}
		}

		var font = Minecraft.getInstance().font;
		int textX = iconX + iconSize + 10;
		int titleColor = active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE;
		int descriptionColor = active ? UiTheme.TEXT_MUTED : 0xFF68727D;
		graphics.drawString(font, getMessage(), textX, y + 7, titleColor, false);
		if (enchanted && active) {
			UiIconEffects.renderEnchantmentGlintText(graphics, font, getMessage().getString(), textX, y + 7, 1.0F);
		}
		graphics.drawString(font, description, textX, y + 22, descriptionColor, false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
		output.add(NarratedElementType.HINT, description);
	}
}
