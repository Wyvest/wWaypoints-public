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
			: enchanted && hovered ? 0x783A304C
			: hovered ? 0x70334355
			: UiTheme.CONTROL_BG_STRONG;
		int border = !active ? UiTheme.CONTROL_BORDER
			: enchanted && hovered ? 0xA078C9FF
			: hovered ? 0x8069B0FF : UiTheme.CONTROL_BORDER_STRONG;

		graphics.fill(x, y, x + width, y + height, background);
		if (enchanted && hovered) renderHoverShine(graphics, x, y, width, height);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
		graphics.hLine(x + 1, x + width - 2, y + 1, 0x16FFFFFF);
		if (enchanted && hovered) {
			graphics.fill(x, y + 1, x + 2, y + height - 1, 0xFFC183FF);
			graphics.fill(x + 2, y + 1, x + 3, y + height - 1, 0xFF69D8FF);
		} else if (hovered) {
			graphics.fill(x, y + 1, x + 2, y + height - 1, UiTheme.ACCENT);
		}

		int iconSize = 18;
		int iconX = x + 10;
		int iconY = y + (height - iconSize) / 2;
		int iconTint = !active ? 0xFF5E6772 : hovered ? 0xFF69B0FF : UiTheme.TEXT_MUTED;
		if (icon != null) {
			WaypointListRenderUtil.blitTintedScaledIcon(graphics, icon, iconX, iconY, iconSize, iconSize, textureSize, iconTint);
			if (enchanted && hovered) {
				UiIconEffects.renderEnchantmentGlint(graphics, icon, iconX, iconY, iconSize, iconSize, textureSize, 1.0F);
			}
		}

		var font = Minecraft.getInstance().font;
		int textX = iconX + iconSize + 10;
		int titleColor = active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE;
		int descriptionColor = active ? UiTheme.TEXT_MUTED : 0xFF68727D;
		graphics.drawString(font, getMessage(), textX, y + 7, titleColor, false);
		if (enchanted && hovered) {
			UiIconEffects.renderEnchantmentGlintText(graphics, font, getMessage().getString(), textX, y + 7, 1.0F);
		}
		graphics.drawString(font, description, textX, y + 22, descriptionColor, false);
	}

	private static void renderHoverShine(GuiGraphics graphics, int x, int y, int width, int height) {
		double phase = (System.currentTimeMillis() % 1500L) / 1500.0D;
		int center = x - 18 + (int)Math.round(phase * (width + 36));
		fillClamped(graphics, x, width, center - 14, center + 15, y, height, 0x0AFFFFFF);
		fillClamped(graphics, x, width, center - 5, center + 6, y, height, 0x12D5C5FF);
		fillClamped(graphics, x, width, center - 1, center + 2, y, height, 0x1C9FEAFF);

		// A few restrained, offset twinkles echo the Ultra treatment without competing with the copy.
		int[] sparkleX = {19, 37, 61, 78, 91};
		int[] sparkleY = {10, 28, 16, 31, 12};
		for (int index = 0; index < sparkleX.length; index++) {
			double twinkle = (Math.sin((phase + index * 0.21D) * Math.PI * 2.0D) + 1.0D) * 0.5D;
			if (twinkle < 0.58D) continue;
			int px = x + Math.round((width - 12) * sparkleX[index] / 100.0F);
			int py = y + Math.min(height - 3, sparkleY[index]);
			int alpha = 18 + (int)Math.round((twinkle - 0.58D) * 58.0D);
			graphics.fill(px, py, px + 1, py + 1, (alpha << 24) | 0xE8DEFF);
		}
	}

	private static void fillClamped(
		GuiGraphics graphics,
		int cardX,
		int cardWidth,
		int fromX,
		int toX,
		int cardY,
		int cardHeight,
		int color
	) {
		int left = Math.max(cardX + 1, fromX);
		int right = Math.min(cardX + cardWidth - 1, toX);
		if (right > left) graphics.fill(left, cardY + 1, right, cardY + cardHeight - 1, color);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
		output.add(NarratedElementType.HINT, description);
	}
}
