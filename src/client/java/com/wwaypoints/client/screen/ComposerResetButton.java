package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
final class ComposerResetButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	static final ResourceLocation RESET_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/reset.png");

	private final Runnable onPress;
	private final boolean orange;
	private final ResourceLocation icon;
	private final int iconTextureSize;
	private boolean pressedVisual;

	ComposerResetButton(int x, int y, int width, int height, Component message, Runnable onPress) {
		this(x, y, width, height, message, onPress, false);
	}

	ComposerResetButton(int x, int y, int width, int height, Component message, Runnable onPress, boolean orange) {
		this(x, y, width, height, message, onPress, orange, RESET_ICON, 10);
	}

	ComposerResetButton(int x, int y, int width, int height, Component message, Runnable onPress, boolean orange, ResourceLocation icon) {
		this(x, y, width, height, message, onPress, orange, icon, 16);
	}

	ComposerResetButton(int x, int y, int width, int height, Component message, Runnable onPress, boolean orange, ResourceLocation icon, int iconTextureSize) {
		super(x, y, width, height, message != null ? message : Component.empty());
		this.onPress = onPress;
		this.orange = orange;
		this.icon = icon != null ? icon : RESET_ICON;
		this.iconTextureSize = Math.max(1, iconTextureSize);
	}

	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y())) {
			this.pressedVisual = true;
			if (this.onPress != null) {
				this.onPress.run();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) {
			this.pressedVisual = false;
		}
		return super.mouseReleased(event);
	}

	public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderButton(g);
	}

	private void renderButton(GuiGraphics g) {
		int x = this.getX();
		int y = this.getY();
		int w = this.getWidth();
		int h = this.getHeight();
		int bg;
		int border;
		int textColor;
		if (this.orange) {
			bg = !this.active ? UiTheme.CONTROL_BG_DISABLED : this.pressedVisual && this.isHovered ? 0x80543A18 : this.isHovered ? 0x70462F14 : 0x603A2812;
			border = this.isHovered && this.active ? 0x80FFB84D : 0x50D89A35;
			textColor = this.active ? 0xFFFFE2B8 : UiTheme.TEXT_SUBTLE;
		} else {
			bg = !this.active ? UiTheme.CONTROL_BG_DISABLED : this.pressedVisual && this.isHovered ? 0x804A2424 : this.isHovered ? 0x70402020 : 0x60382020;
			border = this.isHovered && this.active ? 0x80FF6B6B : 0x40FF6B6B;
			textColor = this.active ? 0xFFFFD8D8 : UiTheme.TEXT_SUBTLE;
		}
		g.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, border);
		g.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);
		int iconSize = Math.min(this.iconTextureSize, Math.max(10, h - 6));
		Font font = Minecraft.getInstance().font;
		String label = this.getMessage() != null ? this.getMessage().getString() : "";
		String ellipsis = "...";
		int maxLabelW = Math.max(0, w - 32 - iconSize - 8);
		if (font.width(label) > maxLabelW && maxLabelW > font.width(ellipsis)) {
			label = font.plainSubstrByWidth(label, maxLabelW - font.width(ellipsis)) + ellipsis;
		}
		int labelW = font.width(label);
		int groupW = iconSize + 8 + labelW;
		int iconX = x + Math.max(8, (w - groupW) / 2);
		int iconY = y + Math.max(0, (h - iconSize) / 2);
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(iconX, iconY);
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(iconSize / (float)this.iconTextureSize, iconSize / (float)this.iconTextureSize);
		com.wwaypoints.client.compat.GuiCompat.blit(g, this.icon, 0, 0, 0.0F, 0.0F, this.iconTextureSize, this.iconTextureSize, this.iconTextureSize, this.iconTextureSize, textColor);
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
		int textX = iconX + iconSize + 8;
		g.drawString(font, Component.literal(label), textX, y + Math.max(0, (h - font.lineHeight) / 2) + 1, textColor, false);
	}

	protected void updateWidgetNarration(NarrationElementOutput out) {
	}
}
