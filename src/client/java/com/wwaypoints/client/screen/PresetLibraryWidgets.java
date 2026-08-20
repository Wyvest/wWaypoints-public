package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class RenderCallbackWidget extends com.wwaypoints.client.compat.CompatAbstractWidget {
	interface Renderer {
		void render(GuiGraphics graphics, int mouseX, int mouseY, float delta);
	}

	private final Renderer renderer;

	RenderCallbackWidget(int x, int y, int width, int height, Renderer renderer) {
		super(x, y, width, height, Component.empty());
		this.renderer = renderer;
		this.active = false;
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (renderer != null) {
			renderer.render(graphics, mouseX, mouseY, delta);
		}
	}

	@Override
	protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
	}
}

final class PresetActionButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final ResourceLocation icon;
	private final Runnable onPress;
	private final boolean danger;
	private final boolean iconOnly;
	private final boolean primary;
	private boolean pressedVisual;
	private int clipTop = Integer.MIN_VALUE;
	private int clipBottom = Integer.MAX_VALUE;

	PresetActionButton(int x, int y, int width, int height, Component label, ResourceLocation icon, Runnable onPress, boolean danger) {
		this(x, y, width, height, label, icon, onPress, danger, false);
	}

	PresetActionButton(int x, int y, int width, int height, Component label, ResourceLocation icon, Runnable onPress, boolean danger, boolean iconOnly) {
		this(x, y, width, height, label, icon, onPress, danger, iconOnly, false);
	}

	PresetActionButton(int x, int y, int width, int height, Component label, ResourceLocation icon, Runnable onPress, boolean danger, boolean iconOnly, boolean primary) {
		super(x, y, width, height, label != null ? label : Component.empty());
		this.icon = icon;
		this.onPress = onPress;
		this.danger = danger;
		this.iconOnly = iconOnly;
		this.primary = primary;
	}

	void setVerticalClip(int top, int bottom) {
		this.clipTop = top;
		this.clipBottom = bottom;
	}

	void clearVerticalClip() {
		this.clipTop = Integer.MIN_VALUE;
		this.clipBottom = Integer.MAX_VALUE;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && this.active && this.visible && event.button() == 0
			&& this.isMouseOver(event.x(), event.y()) && event.y() >= this.clipTop && event.y() <= this.clipBottom) {
			this.pressedVisual = true;
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft != null) {
				this.playDownSound(minecraft.getSoundManager());
			}
			if (this.onPress != null) {
				this.onPress.run();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) {
			this.pressedVisual = false;
		}
		return super.mouseReleased(event);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = getX();
		int y = getY();
		int width = getWidth();
		int height = getHeight();
		int bg = !active ? UiTheme.CONTROL_BG_DISABLED
			: primary ? (pressedVisual && isHovered ? 0x80396FB3 : (isHovered ? 0x66396FB3 : 0x402B5F9F))
			: (pressedVisual && isHovered ? 0x60303030 : (isHovered ? UiTheme.CONTROL_BG_HOVER : UiTheme.CONTROL_BG));
		int border = primary
			? (isHovered && active ? 0xFF6DB6FF : 0xFF4DA3FF)
			: danger
			? (isHovered && active ? 0xFFFF5555 : 0xB0AA3333)
			: (isHovered && active ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);
		int textColor = primary ? (active ? 0xFFEAF6FF : UiTheme.TEXT_SUBTLE)
			: danger ? (active ? 0xFFFF6666 : 0xFF7A4D4D)
			: (active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE);
		int iconTint = primary ? (active ? 0xFFEAF6FF : 0xFF6D7680)
			: danger ? (active ? 0xFFFF6666 : 0xFF7A4D4D)
			: (active ? 0xFFE8EEF6 : 0xFF6D7680);
		graphics.fill(x, y, x + width, y + height, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
		graphics.hLine(x + 1, x + width - 2, y + 1, 0x16FFFFFF);
		if (iconOnly) {
			if (icon != null) {
				int iconSize = 16;
				com.wwaypoints.client.compat.GuiCompat.blit(graphics, icon, x + (width - iconSize) / 2, y + (height - iconSize) / 2, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, iconTint);
			}
			return;
		}
		if (icon != null) {
			int iconSize = 16;
			com.wwaypoints.client.compat.GuiCompat.blit(graphics, icon, x + 10, y + (height - iconSize) / 2, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, iconTint);
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null) {
			String label = getMessage() != null ? getMessage().getString() : "";
			int textX = x + 32;
			int maxWidth = Math.max(0, x + width - 7 - textX);
			if (minecraft.font.width(label) > maxWidth && maxWidth > minecraft.font.width("...")) {
				label = minecraft.font.plainSubstrByWidth(label, maxWidth - minecraft.font.width("...")) + "...";
			}
			graphics.drawString(minecraft.font, Component.literal(label), textX, y + Math.max(0, (height - minecraft.font.lineHeight) / 2) + 1, textColor, false);
		}
	}

	@Override
	protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
		out.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, getMessage());
	}
}
