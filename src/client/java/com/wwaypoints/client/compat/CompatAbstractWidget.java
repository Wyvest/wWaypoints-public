package com.wwaypoints.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
//? if >=26.1 {
/*import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Normalizes Minecraft's scalar and event-object widget input generations. */
public abstract class CompatAbstractWidget extends AbstractWidget {
	protected CompatAbstractWidget(int x, int y, int width, int height, Component message) {
		super(x, y, width, height, message);
	}

	//? if >=26.4 {
	/*// Click routing needs a geometric hit test even after keyboard input.
	@Override
	public boolean isMouseOver(double x, double y) {
		return isActive() && areCoordinatesInRectangle(x, y);
	}

	@Override
	protected final void extractWidgetRenderState(GuiGraphicsExtractor extractor) {
		renderWidget(new GuiGraphics(extractor), extractor.mouseX(), extractor.mouseY(), extractor.partialTicks());
	}

	protected abstract void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick);
	*///?} else if >=26.1 {
	/*@Override
	protected final void extractWidgetRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick) {
		renderWidget(new GuiGraphics(extractor), mouseX, mouseY, partialTick);
	}

	protected abstract void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick);
	*///?}

	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		//? if >=1.21.9 {
		return super.mouseClicked(event, doubleClick);
		//?} else
		//return super.mouseClicked(event.x(), event.y(), event.button());
	}

	public boolean mouseReleased(MouseButtonEvent event) {
		if (event == null) return false;
		//? if >=1.21.9 {
		return super.mouseReleased(event);
		//?} else
		//return super.mouseReleased(event.x(), event.y(), event.button());
	}

	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) return false;
		//? if >=1.21.9 {
		return super.mouseDragged(event, dragX, dragY);
		//?} else
		//return super.mouseDragged(event.x(), event.y(), event.button(), dragX, dragY);
	}

	public boolean keyPressed(KeyEvent event) {
		if (event == null) return false;
		//? if >=1.21.9 {
		return super.keyPressed(event);
		//?} else
		//return super.keyPressed(event.key(), event.scancode(), event.modifiers());
	}

	//? if <1.21.9 {
	/*@Override
	public boolean mouseClicked(double x, double y, int button) {
		return mouseClicked(mouseEvent(x, y, button), Boolean.TRUE.equals(InputCompat.legacyDoubleClick()));
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		return mouseReleased(mouseEvent(x, y, button));
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
		return mouseDragged(mouseEvent(x, y, button), dragX, dragY);
	}

	@Override
	public boolean keyPressed(int key, int scancode, int modifiers) {
		return keyPressed(new KeyEvent(key, scancode, modifiers));
	}

	private static MouseButtonEvent mouseEvent(double x, double y, int button) {
		return new MouseButtonEvent(x, y, InputConstants.Type.MOUSE.getOrCreate(button));
	}
	*///?}
}
