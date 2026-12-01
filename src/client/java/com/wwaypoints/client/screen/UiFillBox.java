package com.wwaypoints.client.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Shared filled-square boolean control used by wWaypoints-style editors and integrations. */
@Environment(EnvType.CLIENT)
public class UiFillBox extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final BooleanSupplier getter;
	private final Consumer<Boolean> setter;

	public UiFillBox(int x, int y, int width, int height, BooleanSupplier getter, Consumer<Boolean> setter) {
		super(x, y, width, height, Component.empty());
		this.getter = getter;
		this.setter = setter;
	}

	private boolean value() {
		return getter != null && getter.getAsBoolean();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			if (setter != null) {
				setter.accept(!value());
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		boolean on = value();
		int x = getX();
		int y = getY();
		int size = Math.min(getWidth(), getHeight());
		int boxX = x + Math.max(0, (getWidth() - size) / 2);
		int boxY = y + Math.max(0, (getHeight() - size) / 2);
		int background = UiTheme.themedColor(0xFF1B1B1B, UiTheme.inputBg());
		int border = on ? UiTheme.accent() : UiTheme.themedColor(0xFF777777, UiTheme.controlBorder());
		if (!on && isHovered && active) {
			border = UiTheme.themedColor(0xFFA0A0A0, UiTheme.controlBorderHover());
		}
		graphics.fill(boxX, boxY, boxX + size, boxY + size, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, boxX, boxY, size, size, border);
		if (on) {
			graphics.fill(boxX + 2, boxY + 2, boxX + size - 2, boxY + size - 2, UiTheme.accent());
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
