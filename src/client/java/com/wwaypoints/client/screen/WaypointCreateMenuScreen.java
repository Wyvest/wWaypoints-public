package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointMenuNavigation;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class WaypointCreateMenuScreen extends ScaledModalScreen {
	private static final int ACTION_HEIGHT = 28;
	private static final int ACTION_GAP = 7;

	private final WaypointListScreen waypointList;

	WaypointCreateMenuScreen(WaypointListScreen waypointList) {
		super(waypointList, Component.literal("Create"), 300, 270, 270);
		this.waypointList = waypointList;
	}

	@Override
	protected void initModal() {
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int y = panelY + 42;

		addAction(x, y, width, "Create Waypoint", () -> waypointList.enterCreateMode(true), true);
		y += ACTION_HEIGHT + ACTION_GAP;

		boolean rootScope = waypointList.nav() == null
			|| waypointList.nav().activeType() == WaypointMenuNavigation.ScopeType.ROOT;
		addAction(x, y, width, "New Folder", waypointList::createFolderFromContext, rootScope);
		y += ACTION_HEIGHT + ACTION_GAP;
		addAction(x, y, width, "New Shared Folder", waypointList::createSharedFolderFromContext, rootScope);
		y += ACTION_HEIGHT + ACTION_GAP;
		boolean folderScope = waypointList.nav() != null
			&& waypointList.nav().activeType() == WaypointMenuNavigation.ScopeType.FOLDER;
		addAction(x, y, width, "Create Group", waypointList::createGroupFromContext, rootScope || folderScope);
		y += ACTION_HEIGHT + ACTION_GAP;
		addAction(x, y, width, "Use Template", waypointList::openTemplatePicker, true);

		int cancelWidth = 90;
		addModalWidget(new UiButton(
			panelX + panelWidth - padding - cancelWidth,
			panelY + panelHeight - padding - buttonHeight,
			cancelWidth,
			buttonHeight,
			Component.literal("Cancel"),
			this::closeToParent
		));
	}

	private void addAction(int x, int y, int width, String label, Runnable action, boolean active) {
		UiButton button = new UiButton(
			x,
			y,
			width,
			ACTION_HEIGHT,
			Component.literal(label),
			() -> runOnWaypointList(action),
			true,
			UiButton.Style.PRIMARY
		);
		button.active = active;
		addModalWidget(button);
	}

	private void runOnWaypointList(Runnable action) {
		Screen parentScreen = parent;
		closeToParent();
		if (action != null && parentScreen == waypointList) {
			action.run();
		}
	}
}
