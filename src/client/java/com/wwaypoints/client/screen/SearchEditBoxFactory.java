package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class SearchEditBoxFactory {
	static final ResourceLocation SEARCH_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/search.png");

	private static final int DEFAULT_LEFT_PAD = 24;
	private static final int DEFAULT_RIGHT_PAD = 6;

	private SearchEditBoxFactory() {
	}

	static EditBox create(Font font, int x, int y, int width, int height, Component message) {
		return create(font, x, y, width, height, message, DEFAULT_LEFT_PAD, DEFAULT_RIGHT_PAD);
	}

	static EditBox create(Font font, int x, int y, int width, int height, Component message, int leftPad, int rightPad) {
		int padLeft = Math.max(0, leftPad);
		int padRight = Math.max(0, rightPad);
		OffsetEditBox searchBox = new OffsetEditBox(
			font,
			x,
			y,
			Math.max(1, width),
			height,
			message,
			Math.max(0, (height - font.lineHeight) / 2) + 1
		)
			.withUiChrome(padLeft, padRight)
			.withCompactChrome()
			.withLeadingIcon(SEARCH_ICON, Math.min(16, Math.max(10, height)));
		searchBox.setBordered(false);
		return searchBox;
	}

	static void setBounds(AbstractWidget searchBox, int x, int y, int width, int height) {
		if (searchBox instanceof OffsetEditBox offset) {
			offset.setUiChromeBounds(x, y, width, height);
		} else if (searchBox != null) {
			searchBox.setX(x);
			searchBox.setY(y);
			searchBox.setWidth(width);
			CompatWidget.setHeight(searchBox, height);
		}
	}
}
