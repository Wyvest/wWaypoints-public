package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class GlassyToggle extends AbstractWidget {
	private final BooleanSupplier getter;
	private final Consumer<Boolean> setter;

	public GlassyToggle(int x, int y, int w, int h, BooleanSupplier getter, Consumer<Boolean> setter) {
		super(x, y, w, h, Component.empty());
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
	protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		boolean on = value();
		int track = on ? 0x404C9AFF : (active ? GlassyTheme.CONTROL_BG : GlassyTheme.CONTROL_BG_DISABLED);
		int border = isHovered && active ? GlassyTheme.CONTROL_BORDER_HOVER : GlassyTheme.CONTROL_BORDER;
		int knob = on ? 0xFFEAF4FF : 0xFFE6E6E6;

		guiGraphics.fill(x, y, x + w, y + h, track);
		guiGraphics.renderOutline(x, y, w, h, border);

		int knobSize = Math.max(8, h - 6);
		int knobX = on ? (x + w - knobSize - 3) : (x + 3);
		int knobY = y + (h - knobSize) / 2;
		guiGraphics.fill(knobX, knobY, knobX + knobSize, knobY + knobSize, knob);
		guiGraphics.renderOutline(knobX, knobY, knobSize, knobSize, 0x60FFFFFF);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
		narrationElementOutput.add(NarratedElementType.TITLE, Component.literal(value() ? "Enabled" : "Disabled"));
	}
}
