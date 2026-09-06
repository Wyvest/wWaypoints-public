package com.wwaypoints.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class SettingsSearchBoxFactory {
	private SettingsSearchBoxFactory() {
	}

	static EditBox create(Font font, int panelLeft, int panelTop, int panelWidth, String query, Consumer<String> responder) {
		boolean activeQuery = query != null && !SettingsSearchUtil.normalizeQuery(query).isEmpty();
		int maxSearchW = activeQuery ? Math.max(260, panelWidth - 300) : Math.max(260, panelWidth - 130);
		int searchW = Math.min(maxSearchW, Math.max(260, Math.round(panelWidth * 0.72F)));
		int searchX = panelLeft + 14;
		EditBox searchBox = SearchEditBoxFactory.create(font, searchX, panelTop - 1, searchW, 18, Component.literal("Settings search"), 30, 26);
		if (searchBox instanceof OffsetEditBox offset) {
			offset.withClearButton();
		}
		searchBox.setMaxLength(80);
		searchBox.setValue(query != null ? query : "");
		searchBox.setHint(Component.literal("Search settings..."));
		searchBox.setTextColor(-1381654);
		searchBox.setTextColorUneditable(-7364429);
		searchBox.setResponder(responder);
		return searchBox;
	}
}







