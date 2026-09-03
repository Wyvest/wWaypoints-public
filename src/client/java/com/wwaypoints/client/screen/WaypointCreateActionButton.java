package com.wwaypoints.client.screen;

import com.wwaypoints.client.SharedFolderGlintTuning;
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
		SharedFolderGlintTuning.Style style = SharedFolderGlintTuning.style();
		int background = !active ? UiTheme.CONTROL_BG_DISABLED
			: pressed && hovered ? 0x883A5270
			: enchanted && hovered ? 0x70312649
			: hovered ? 0x70334355
			: UiTheme.CONTROL_BG_STRONG;
		int border = !active ? UiTheme.CONTROL_BORDER
			: enchanted && hovered ? 0xD09B68DA
			: hovered ? 0x8069B0FF : UiTheme.CONTROL_BORDER_STRONG;

		graphics.fill(x, y, x + width, y + height, background);
		if (enchanted && (hovered || style == SharedFolderGlintTuning.Style.AURORA)) {
			renderAnimatedPurpleGradient(graphics, x, y, width, height, hovered, style);
		}
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
		if (enchanted && hovered && style == SharedFolderGlintTuning.Style.AURORA) {
			com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x + 1, y + 1, width - 2, height - 2, 0x309E6CDA);
		}
		graphics.hLine(x + 1, x + width - 2, y + 1, 0x16FFFFFF);
		if (enchanted && hovered) {
			graphics.fill(x, y + 1, x + 2, y + height - 1, 0xFFC183FF);
		} else if (hovered) {
			graphics.fill(x, y + 1, x + 2, y + height - 1, UiTheme.ACCENT);
		}

		int iconSize = 18;
		int iconX = x + 10;
		int iconY = y + (height - iconSize) / 2;
		int iconTint = !active ? 0xFF5E6772 : enchanted && hovered ? 0xFFB58AF0 : hovered ? 0xFF69B0FF : UiTheme.TEXT_MUTED;
		if (icon != null) {
			WaypointListRenderUtil.blitTintedScaledIcon(graphics, icon, iconX, iconY, iconSize, iconSize, textureSize, iconTint);
			if (enchanted) {
				float glintAlpha = hovered ? 1.45F : style == SharedFolderGlintTuning.Style.AURORA ? 0.72F : 1.0F;
				long glintPeriod = hovered ? 1050L : 1800L;
				UiIconEffects.renderEnchantmentGlint(
					graphics, icon, iconX, iconY, iconSize, iconSize, textureSize, glintAlpha, glintPeriod
				);
			}
		}

		var font = Minecraft.getInstance().font;
		int textX = iconX + iconSize + 10;
		int titleColor = active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE;
		int descriptionColor = active ? UiTheme.TEXT_MUTED : 0xFF68727D;
		graphics.drawString(font, getMessage(), textX, y + 7, titleColor, false);
		if (enchanted && style != SharedFolderGlintTuning.Style.AURORA) {
			UiIconEffects.renderEnchantmentGlintText(
				graphics,
				font,
				getMessage().getString(),
				textX,
				y + 7,
				hovered ? 1.35F : 1.0F,
				hovered ? 1350L : 2400L
			);
		}
		graphics.drawString(font, description, textX, y + 22, descriptionColor, false);
		if (enchanted && hovered && style == SharedFolderGlintTuning.Style.SPARKLES) {
			renderHoverSparkles(graphics, x, y, width, height);
		}
	}

	private static void renderAnimatedPurpleGradient(
		GuiGraphics graphics,
		int x,
		int y,
		int width,
		int height,
		boolean hovered,
		SharedFolderGlintTuning.Style style
	) {
		double phase = (System.currentTimeMillis() % (hovered ? 2600L : 5200L)) / (double)(hovered ? 2600L : 5200L);
		int baseAlpha = hovered ? (style == SharedFolderGlintTuning.Style.AURORA ? 34 : 27) : 8;
		int pulseAlpha = hovered ? (style == SharedFolderGlintTuning.Style.AURORA ? 40 : 31) : 15;
		for (int offset = 1; offset < width - 1; offset++) {
			double position = offset / (double)Math.max(1, width - 2);
			double firstWave = (Math.sin((position * 1.35D - phase) * Math.PI * 2.0D) + 1.0D) * 0.5D;
			double secondWave = (Math.sin((position * 0.7D + phase * 0.8D + 0.32D) * Math.PI * 2.0D) + 1.0D) * 0.5D;
			double blend = firstWave * 0.68D + secondWave * 0.32D;
			int alpha = baseAlpha + (int)Math.round(blend * pulseAlpha);
			int red = 103 + (int)Math.round(blend * 30.0D);
			int green = 50 + (int)Math.round(blend * 18.0D);
			int blue = 139 + (int)Math.round(blend * 45.0D);
			graphics.fill(x + offset, y + 1, x + offset + 1, y + height - 1,
				(alpha << 24) | (red << 16) | (green << 8) | blue);
		}
	}

	private static void renderHoverSparkles(GuiGraphics graphics, int x, int y, int width, int height) {
		double phase = (System.currentTimeMillis() % 1800L) / 1800.0D;
		int[] sparkleX = {8, 20, 34, 48, 63, 77, 90, 97};
		int[] sparkleY = {9, 29, 14, 31, 10, 26, 16, 33};
		for (int index = 0; index < sparkleX.length; index++) {
			double twinkle = (Math.sin((phase - sparkleX[index] / 118.0D) * Math.PI * 2.0D) + 1.0D) * 0.5D;
			if (twinkle < 0.60D) continue;
			int px = x + Math.round((width - 12) * sparkleX[index] / 100.0F);
			int py = y + Math.min(height - 3, sparkleY[index]);
			int alpha = 22 + (int)Math.round((twinkle - 0.60D) * 180.0D);
			graphics.fill(px, py, px + 1, py + 1, (alpha << 24) | 0xE8DEFF);
			if (twinkle > 0.86D && index % 2 == 0) {
				int softAlpha = Math.max(8, alpha / 2);
				graphics.fill(px - 1, py, px, py + 1, (softAlpha << 24) | 0xC9A9FF);
				graphics.fill(px + 1, py, px + 2, py + 1, (softAlpha << 24) | 0xC9A9FF);
			}
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
		output.add(NarratedElementType.HINT, description);
	}
}
