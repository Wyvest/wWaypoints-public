package com.wwaypoints.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class SettingsSearchBoxFactory {
	private static final Identifier SEARCH_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/search.png");

	private SettingsSearchBoxFactory() {
	}

	static EditBox create(Font font, int panelLeft, int panelTop, int panelWidth, String query, Consumer<String> responder) {
		boolean activeQuery = query != null && !SettingsSearchUtil.normalizeQuery(query).isEmpty();
		int maxSearchW = activeQuery ? Math.max(260, panelWidth - 430) : 520;
		int searchW = Math.min(maxSearchW, Math.max(260, Math.round(panelWidth * 0.62F)));
		int searchX = panelLeft + 14;
		EditBox searchBox = new OffsetEditBox(font, searchX + 30, panelTop, searchW - 56, 16, Component.literal("Settings search"), 1)
			.withUiChrome(30, 26)
			.withClearButton()
			.withLeadingIcon(SEARCH_ICON, 16);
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







