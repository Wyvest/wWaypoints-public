package com.wwaypoints.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class SettingsSearchBoxFactory {
	private SettingsSearchBoxFactory() {
	}

	static EditBox create(Font font, int panelLeft, int panelTop, int panelWidth, String query, Consumer<String> responder) {
		int searchW = Math.min(360, Math.max(220, Math.round(panelWidth * 0.38F)));
		int searchX = panelLeft + 14;
		EditBox searchBox = new OffsetEditBox(font, searchX + 4, panelTop + 2, searchW - 8, 16, Component.literal("Settings search"), 1)
			.withUiChrome();
		searchBox.setMaxLength(80);
		searchBox.setValue(query != null ? query : "");
		searchBox.setHint(Component.literal("Search settings..."));
		searchBox.setBordered(false);
		searchBox.setTextColor(-1381654);
		searchBox.setTextColorUneditable(-7364429);
		searchBox.setResponder(responder);
		return searchBox;
	}
}







