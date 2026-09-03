package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointMenuNavigation;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class WaypointCreateMenuScreen extends ScaledModalScreen {
	private static final int ACTION_HEIGHT = 40;
	private static final int ACTION_GAP = 5;
	private static final ResourceLocation WAYPOINT_ICON = icon("nav_waypoints.png");
	private static final ResourceLocation FOLDER_ICON = icon("folder_closed.png");
	private static final ResourceLocation GROUP_ICON = icon("open_menu.png");
	private static final ResourceLocation TEMPLATE_ICON = icon("import.png");
	private static final ResourceLocation CLOSE_ICON = icon("close.png");

	private final WaypointListScreen waypointList;
	private boolean choosingSharedFolderType;

	WaypointCreateMenuScreen(WaypointListScreen waypointList) {
		super(waypointList, Component.literal("Create"), 340, 320, 320);
		this.waypointList = waypointList;
	}

	@Override
	protected void initModal() {
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int y = panelY + 50;

		addCloseButton();
		if (choosingSharedFolderType) {
			addSharedFolderChoices(x, y, width);
			addFooterButton("Back", this::showMainMenu);
			return;
		}

		addAction(x, y, width, "Create Waypoint", "Place a waypoint at the selected location.", WAYPOINT_ICON, 16,
			() -> waypointList.enterCreateMode(true), true, true);
		y += ACTION_HEIGHT + ACTION_GAP;

		boolean rootScope = waypointList.nav() == null
			|| waypointList.nav().activeType() == WaypointMenuNavigation.ScopeType.ROOT;
		addAction(x, y, width, "New Folder", "Organize waypoints inside a folder.", FOLDER_ICON, 16,
			waypointList::createFolderFromContext, rootScope, false);
		y += ACTION_HEIGHT + ACTION_GAP;
		addSharedFolderEntry(x, y, width, rootScope);
		y += ACTION_HEIGHT + ACTION_GAP;
		boolean folderScope = waypointList.nav() != null
			&& waypointList.nav().activeType() == WaypointMenuNavigation.ScopeType.FOLDER;
		addAction(x, y, width, "Create Group", "Organize nearby waypoints into a collapsible group.", GROUP_ICON, 16,
			waypointList::createGroupFromContext, rootScope || folderScope, false);
		y += ACTION_HEIGHT + ACTION_GAP;
		addAction(x, y, width, "Use Template", "Create from a saved waypoint template.", TEMPLATE_ICON, 16,
			waypointList::openTemplatePicker, true, false);

		addFooterButton("Cancel", this::closeToParent);
	}

	private void addCloseButton() {
		addModalWidget(new UiTextureButton(
			panelX + panelWidth - 20,
			panelY + 4,
			16,
			16,
			Component.literal("Close"),
			() -> CLOSE_ICON,
			10,
			3,
			this::closeToParent
		).withIconTint(() -> UiTheme.TEXT_MUTED));
	}

	private void addFooterButton(String label, Runnable action) {
		int buttonWidth = 90;
		addModalWidget(new UiButton(
			panelX + panelWidth - padding - buttonWidth,
			panelY + panelHeight - padding - buttonHeight,
			buttonWidth,
			buttonHeight,
			Component.literal(label),
			action
		));
	}

	@Override
	protected void renderModalContent(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		String prompt = choosingSharedFolderType ? "Choose a shared folder type" : "Choose what to create";
		graphics.drawString(font, Component.literal(prompt), panelX + padding, panelY + 32, UiTheme.TEXT_MUTED, false);
		graphics.hLine(panelX + padding, panelX + panelWidth - padding - 1, panelY + 46, UiTheme.PANEL_BORDER);
		graphics.hLine(panelX + padding, panelX + panelWidth - padding - 1,
			panelY + panelHeight - padding - buttonHeight - 6, UiTheme.PANEL_BORDER);
	}

	private void addAction(
		int x,
		int y,
		int width,
		String label,
		String description,
		ResourceLocation icon,
		int textureSize,
		Runnable action,
		boolean active,
		boolean runBeforeClose
	) {
		WaypointCreateActionButton button = new WaypointCreateActionButton(
			x,
			y,
			width,
			ACTION_HEIGHT,
			Component.literal(label),
			Component.literal(description),
			icon,
			textureSize,
			() -> runOnWaypointList(action, runBeforeClose),
			WaypointCreateActionButton.VisualStyle.DEFAULT
		);
		button.active = active;
		addModalWidget(button);
	}

	private void addSharedFolderEntry(int x, int y, int width, boolean active) {
		WaypointCreateActionButton button = new WaypointCreateActionButton(
			x, y, width, ACTION_HEIGHT,
			Component.literal("New Shared Folder"),
			Component.literal("Keep a folder live with other players."),
			FOLDER_ICON, 16, this::showSharedFolderChoices,
			WaypointCreateActionButton.VisualStyle.PARTY_SHARED
		);
		button.active = active;
		addModalWidget(button);
	}

	private void addSharedFolderChoices(int x, int y, int width) {
		WaypointCreateActionButton normal = new WaypointCreateActionButton(
			x,
			y,
			width,
			ACTION_HEIGHT,
			Component.literal("Normal Shared Folder"),
			Component.literal("Sync a folder with invited players for this world."),
			FOLDER_ICON,
			16,
			() -> runOnWaypointList(waypointList::createSharedFolderFromContext, false),
			WaypointCreateActionButton.VisualStyle.NORMAL_SHARED
		);
		addModalWidget(normal);

		WaypointCreateActionButton party = new WaypointCreateActionButton(
			x,
			y + ACTION_HEIGHT + ACTION_GAP,
			width,
			ACTION_HEIGHT,
			Component.literal("Party Folder"),
			Component.literal("Temporary waypoints for this server."),
			FOLDER_ICON,
			16,
			() -> ScreenPopupHost.open(this, new PartySyncScreen(this, null)),
			WaypointCreateActionButton.VisualStyle.PARTY_SHARED
		);
		addModalWidget(party);
	}

	private void showSharedFolderChoices() {
		choosingSharedFolderType = true;
		init();
	}

	private void showMainMenu() {
		choosingSharedFolderType = false;
		init();
	}

	private static ResourceLocation icon(String fileName) {
		return com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/" + fileName);
	}

	private void runOnWaypointList(Runnable action, boolean runBeforeClose) {
		Screen parentScreen = parent;
		if (runBeforeClose && action != null && parentScreen == waypointList) action.run();
		closeToParent();
		if (!runBeforeClose && action != null && parentScreen == waypointList) action.run();
	}
}
