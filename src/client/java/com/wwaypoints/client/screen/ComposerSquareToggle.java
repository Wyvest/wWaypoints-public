package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@Environment(EnvType.CLIENT)
final class ComposerSquareToggle extends AbstractWidget {
	private final BooleanSupplier getter;
	private final Consumer<Boolean> setter;

	ComposerSquareToggle(int x, int y, int width, int height, BooleanSupplier getter, Consumer<Boolean> setter) {
		super(x, y, width, height, Component.empty());
		this.getter = getter;
		this.setter = setter;
	}

	private boolean value() {
		return this.getter != null && this.getter.getAsBoolean();
	}

	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y())) {
			if (this.setter != null) {
				this.setter.accept(!this.value());
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		boolean on = this.value();
		int x = this.getX();
		int y = this.getY();
		int size = Math.min(this.getWidth(), this.getHeight());
		int boxX = x + Math.max(0, (this.getWidth() - size) / 2);
		int boxY = y + Math.max(0, (this.getHeight() - size) / 2);
		int bg = -15000805;
		int border = on ? -11756801 : -8947849;
		if (!on && this.isHovered && this.active) {
			border = -6250336;
		}
		g.fill(boxX, boxY, boxX + size, boxY + size, bg);
		g.renderOutline(boxX, boxY, size, size, border);
		if (on) {
			g.fill(boxX + 2, boxY + 2, boxX + size - 2, boxY + size - 2, -11756801);
		}
	}

	protected void updateWidgetNarration(NarrationElementOutput out) {
	}
}
