package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class TemplateListUi {
	private TemplateListUi() {
	}

	static boolean contains(double mouseX, double mouseY, int listX, int listY, int listW, int listH) {
		return mouseX >= listX && mouseX <= listX + listW && mouseY >= listY && mouseY <= listY + listH;
	}

	static void placeRowWidget(AbstractWidget widget, int y, int top, int bottom, boolean dragging) {
		widget.setY(y);
		WidgetVisibility.set(widget, !dragging && y >= top && y + widget.getHeight() <= bottom);
	}

	static int indexAt(double mouseY, int listY, int rowH, int visibleRows, int scrollRow, int size) {
		int row = (int)((mouseY - listY) / rowH);
		if (row < 0 || row >= visibleRows) return -1;
		int idx = scrollRow + row;
		return idx >= 0 && idx < size ? idx : -1;
	}

	static void renderEmpty(GuiGraphics g, Font font, String text, int centerX, int centerY) {
		g.drawCenteredString(font, Component.literal(text != null ? text : "No templates yet"), centerX, centerY - 4, UiTheme.TEXT_SUBTLE);
	}

	static void renderScrollbar(GuiGraphics g, int size, int visibleRows, int scrollRow, int listX, int listY, int listW, int listH) {
		if (size <= visibleRows) {
			return;
		}
		int trackX = listX + listW + 3;
		int trackY0 = listY;
		int trackY1 = listY + listH;
		int trackH = trackY1 - trackY0;
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackY0, trackH, visibleRows, size, scrollRow, 18);
		if (thumb == null) {
			return;
		}
		g.fill(trackX, trackY0, trackX + 2, trackY1, 0x3FFFFFFF);
		g.fill(trackX, thumb.y(), trackX + 2, thumb.y() + thumb.height(), 0xB0FFFFFF);
	}
}
