package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class WaypointListModeHeaderRenderer {
	private WaypointListModeHeaderRenderer() {
	}

	record State(boolean visible, boolean createMode, String title, String helperText) {
	}

	static State state(int selectedCount, EditCollection bulkCollection, Waypoint selected) {
		if (selectedCount > 1 && bulkCollection == null) {
			return new State(false, false, "", "");
		}
		boolean createMode = selected == null && bulkCollection == null;
		String title = createMode ? "Create waypoint" : editTitle(bulkCollection, selected);
		String helperText = createMode
			? "Fill details then press Create"
			: (bulkCollection != null ? "Changes apply to all selected items" : "Changes save automatically");
		return new State(true, createMode, title, helperText);
	}

	private static String editTitle(EditCollection bulkCollection, Waypoint waypoint) {
		if (bulkCollection != null) {
			return "Edit " + bulkCollection.pluralLabel;
		}
		if (waypoint == null) {
			return "Edit waypoint";
		}
		return switch (waypoint.getType()) {
			case CLUMP -> "Edit clump";
			case GROUP -> "Edit group";
			case FOLDER -> com.wwaypoints.client.sharing.WaypointSharingService.get().sharedFolderFor(waypoint) != null
				? "Edit Shared folder"
				: "Edit folder";
			case NORMAL -> "Edit waypoint";
		};
	}

	static void render(GuiGraphics guiGraphics, Font font, int detailsLeft, int detailsWidth, int modeHintY, int modeHintHeight, boolean createMode, String title, String helperText, boolean titleOnly) {
		int titleColor = createMode ? UiTheme.ACCENT : 0xFFC98A3D;
		int subtitleColor = UiTheme.TEXT_SUBTLE;
		int separatorColor = 0x35FFFFFF;
		int x = detailsLeft;
		int y = modeHintY;
		int padX = 10;
		int titleX = x + padX;
		int titleY = y + 3;
		Component titleComponent = Component.literal(title).withStyle(net.minecraft.network.chat.Style.EMPTY.withBold(true));
		guiGraphics.drawString(font, titleComponent, titleX, titleY, titleColor, false);
		if (!titleOnly && helperText != null && !helperText.isBlank() && modeHintHeight >= font.lineHeight * 2 + 6) {
			int subtitleY = titleY + font.lineHeight + 4;
			guiGraphics.drawString(font, Component.literal(helperText), titleX, subtitleY, subtitleColor, false);
		}
		int sepY = y + modeHintHeight - 1;
		guiGraphics.fill(x, sepY, x + detailsWidth, sepY + 1, separatorColor);
	}
}







