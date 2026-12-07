package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointIcons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

public final class UiIconButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final Runnable onPress;
	private final Supplier<String> iconIdSupplier;
	private final Supplier<Component> labelSupplier;
	private boolean pressedVisual;

	public UiIconButton(int x, int y, int w, int h, Runnable onPress, Supplier<String> iconIdSupplier, Supplier<Component> labelSupplier) {
		super(x, y, w, h, Component.empty());
		this.onPress = onPress;
		this.iconIdSupplier = iconIdSupplier;
		this.labelSupplier = labelSupplier;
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
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (UiKeyActivation.canActivate(this, event)) {
			if (onPress != null) onPress.run();
			return true;
		}
		return super.keyPressed(event);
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
		int w = getWidth();
		int h = getHeight();

		int bg;
		if (!active) {
			bg = UiTheme.controlBgDisabled();
		} else if (pressedVisual && isHovered) {
			bg = 0x60202020;
		} else if (isHovered || isFocused()) {
			bg = UiTheme.controlBgHover();
		} else {
			bg = UiTheme.controlBg();
		}
		int border = (isHovered || isFocused()) && active ? UiTheme.controlBorderHover() : UiTheme.controlBorder();
		guiGraphics.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, border);
		guiGraphics.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);
		if (pressedVisual && isHovered) {
			guiGraphics.hLine(x + 1, x + w - 2, y + 1, 0x24000000);
			guiGraphics.vLine(x + 1, y + 1, y + h - 2, 0x24000000);
		}

		String iconId = iconIdSupplier != null ? iconIdSupplier.get() : null;
		int iconX = x + 6;
		int iconY = y + (h - 16) / 2;
		if (iconId != null && !iconId.isBlank()) {
			try {
				WaypointIcons.renderIcon(guiGraphics, iconId, iconX, iconY);
			} catch (Throwable ignored) {
			}
		}

		Minecraft mc = Minecraft.getInstance();
		Component label = labelSupplier != null ? labelSupplier.get() : Component.empty();
		String s = label != null ? label.getString() : "";

		int textX = iconX + 18;
		int maxW = Math.max(0, (x + w - 6) - textX);
		String ellipsis = "…";
		if (mc.font.width(s) > maxW && maxW > mc.font.width(ellipsis)) {
			s = mc.font.plainSubstrByWidth(s, maxW - mc.font.width(ellipsis)) + ellipsis;
		}
		int textY = y + Math.max(0, (h - mc.font.lineHeight) / 2);
		guiGraphics.drawString(mc.font, Component.literal(s), textX, textY, active ? UiTheme.text() : UiTheme.textSubtle(), false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
		Component label = labelSupplier != null ? labelSupplier.get() : Component.empty();
		narrationElementOutput.add(NarratedElementType.TITLE, label != null ? label : Component.empty());
	}

	/** Native front ends: the icon id and label this button shows. */
	public String nativeIconId() { return iconIdSupplier != null ? iconIdSupplier.get() : null; }
	public Component nativeLabel() { return labelSupplier != null ? labelSupplier.get() : Component.empty(); }
}
