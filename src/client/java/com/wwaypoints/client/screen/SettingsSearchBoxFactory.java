package com.wwaypoints.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class SettingsSearchBoxFactory {
	private SettingsSearchBoxFactory() {
	}

	static EditBox create(Font font, int panelLeft, int panelTop, int panelWidth, String query, Consumer<String> responder) {
		int searchW = Math.max(60, panelWidth - 20);
		int searchX = panelLeft + 10;
		EditBox searchBox = SearchEditBoxFactory.create(font, searchX, panelTop - 1, searchW, 18, Component.literal("Settings search"), 30, 26);
		if (searchBox instanceof OffsetEditBox offset) {
			offset.withClearButton();
		}
		searchBox.setMaxLength(80);
		searchBox.setValue(query != null ? query : "");
		var hint = Component.literal("Search...");
		if (UiTheme.followsOneClient()) hint.withStyle(style -> style.withColor(UiTheme.textMuted() & 0xFFFFFF));
		searchBox.setHint(hint);
		searchBox.setTextColor(UiTheme.themedColor(-1381654, UiTheme.text()));
		searchBox.setTextColorUneditable(UiTheme.themedColor(-7364429, UiTheme.textMuted()));
		searchBox.setResponder(responder);
		return searchBox;
	}
}







