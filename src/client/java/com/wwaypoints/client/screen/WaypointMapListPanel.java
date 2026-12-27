package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** The real wWaypoints tree/list rendered without its editor pane for map embedding. */
public final class WaypointMapListPanel extends WaypointListScreen {
	static final int EDIT_ZONE_WIDTH = 24;
	static final Identifier PENCIL_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/pencil2.png");
	private final Actions actions;
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	private static final int HEADER_CONTROL_HEIGHT = 20;
	private static final int HEADER_CONTROL_GAP = 4;

	public WaypointMapListPanel(Actions actions) {
		super(null, null, null, false);
		this.actions = actions;
	}

	public void initialize(int screenWidth, int screenHeight) {
		//? if >=1.21.11 {
		resize(screenWidth, screenHeight);
		//?} else
		//resize(net.minecraft.client.Minecraft.getInstance(), screenWidth, screenHeight);
		screenScale = 1.0F;
		applyPanelBounds();
		applySearchFilter();
		rebuildList();
	}

	public void setPanelBounds(int left, int top, int width, int height) {
		panelLeft = left;
		panelTop = top;
		panelWidth = Math.max(180, width);
		panelHeight = Math.max(80, height);
		applyPanelBounds();
	}

	private void applyPanelBounds() {
		listLeft = panelLeft + 7;
		listTop = panelTop + 52;
		listWidth = Math.max(1, panelWidth - 14);
		listHeight = Math.max(1, panelHeight - 59);
		windowLeft = panelLeft;
		windowTop = panelTop;
		windowWidth = panelWidth;
		windowHeight = panelHeight;
		layoutHeaderControls();
	}

	private void layoutHeaderControls() {
		if (backButton == null || folderToggleButton == null || searchBox == null) return;
		int y = panelTop + 27;
		int buttonWidth = HEADER_CONTROL_HEIGHT;
		WidgetVisibility.set(backButton, true);
		backButton.setX(listLeft);
		backButton.setY(y);
		backButton.setWidth(buttonWidth);
		folderToggleButton.setX(listLeft + buttonWidth + HEADER_CONTROL_GAP);
		folderToggleButton.setY(y);
		folderToggleButton.setWidth(buttonWidth);
		int toggleSpace = WidgetVisibility.get(folderToggleButton) ? buttonWidth + HEADER_CONTROL_GAP : 0;
		int searchX = listLeft + buttonWidth + HEADER_CONTROL_GAP + toggleSpace;
		SearchEditBoxFactory.setBounds(searchBox, searchX, y, Math.max(40, listLeft + listWidth - searchX), HEADER_CONTROL_HEIGHT);
		WidgetVisibility.set(searchBox, true);
		if (dimensionButton != null) WidgetVisibility.set(dimensionButton, false);
	}

	public void renderPanel(GuiGraphics graphics, int mouseX, int mouseY, int tooltipMouseX, int tooltipMouseY, float delta) {
		// The hosted panel bypasses WaypointListScreenRenderer, so it must advance
		// the shared fold lifecycle before drawing its tree and header controls.
		updateFoldAnimations();
		updateFolderToggleButtonState();
		layoutHeaderControls();
		graphics.fill(panelLeft + 3, panelTop + 4, panelLeft + panelWidth + 3, panelTop + panelHeight + 4, 0x70000000);
		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, UiTheme.POPUP_PANEL_BG);
		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 24, UiTheme.POPUP_HEADER_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, panelLeft, panelTop, panelWidth, panelHeight, UiTheme.ACCENT);
		graphics.drawString(screenFont(), Component.literal("Waypoints"), panelLeft + 9, panelTop + 8, UiTheme.TEXT, false);
		com.wwaypoints.client.compat.GuiCompat.render(backButton, graphics, mouseX, mouseY, delta);
		if (WidgetVisibility.get(folderToggleButton)) com.wwaypoints.client.compat.GuiCompat.render(folderToggleButton, graphics, mouseX, mouseY, delta);
		com.wwaypoints.client.compat.GuiCompat.render(searchBox, graphics, mouseX, mouseY, delta);
		WaypointListDetailsRenderCoordinator.renderFolderToggleIcon(this, graphics);
		renderList(graphics, mouseX, mouseY);
		WaypointListScrollbarRenderer.render(graphics, layoutContentHeight, listScrollPadding, listHeight, listLeft, listWidth, listTop, listScroll);
		ListEntry hovered = entryAt(mouseX, mouseY);
		if (hovered != null && mouseX >= listLeft + listWidth - EDIT_ZONE_WIDTH) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(graphics,
				Component.literal(isWaypointLockedIncludingContainers(hovered.waypoint) ? "Locked" : "Edit waypoint"),
				tooltipMouseX,
				tooltipMouseY
			);
		} else if (backButton.isMouseOver(mouseX, mouseY)) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(graphics, Component.literal("Back"), tooltipMouseX, tooltipMouseY);
		} else if (WidgetVisibility.get(folderToggleButton) && folderToggleButton.isMouseOver(mouseX, mouseY)) {
			String label = folderToggleButton.active ? (isFolderToggleOpen() ? "Collapse all" : "Expand all") : (hasFolderToggleTargets() ? "Search is active" : "No folders or groups");
			com.wwaypoints.client.compat.GuiCompat.tooltip(graphics, Component.literal(label), tooltipMouseX, tooltipMouseY);
		}
		renderContextMenu(graphics, mouseX, mouseY);
	}

	public boolean panelMouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		if (WaypointListTickController.refreshIfSelectionReplaced(this)) return contains(event.x(), event.y());
		if (contextMenuOpen) {
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleContextMenuClick(event.x(), event.y())) return true;
			if (!isMouseOverContextMenu(event.x(), event.y())) closeContextMenu();
			return true;
		}
		if (!contains(event.x(), event.y())) return false;
		layoutHeaderControls();
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && searchBox.isMouseOver(event.x(), event.y())) {
			setFocused(searchBox);
			searchBox.setFocused(true);
			com.wwaypoints.client.compat.InputCompat.mouseClicked(searchBox, event, doubleClick);
			return true;
		}
		if (getFocused() == searchBox) setFocused(null);
		searchBox.setFocused(false);
		if (backButton.mouseClicked(event, doubleClick)
			|| (WidgetVisibility.get(folderToggleButton) && folderToggleButton.mouseClicked(event, doubleClick))) return true;
		if (event.y() < listTop) return true;
		ListEntry entry = entryAt(event.x(), event.y());
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			if (entry == null) {
				WaypointListSelectionController.clearMultiSelection(this);
				if (selected != null) enterCreateMode(false);
			} else if (multiSelectedIds.isEmpty() || !multiSelectedIds.contains(entry.waypoint.getId())) {
				WaypointListSelectionController.clearMultiSelection(this);
				selectWaypoint(entry.waypoint);
			}
			openContextMenu(entry, (int)event.x(), (int)event.y());
			return true;
		}
		if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
		if (WaypointListScrollbarInput.mouseClicked(this, event)) return true;
		if (entry == null || entry.waypoint == null) {
			WaypointListSelectionController.clearMultiSelection(this);
			selectWaypoint(null);
			return true;
		}
		if (event.x() >= listLeft + listWidth - EDIT_ZONE_WIDTH) {
			if (actions != null && !isWaypointLockedIncludingContainers(entry.waypoint)) actions.edit(entry.waypoint.getId());
			return true;
		}
		WaypointListMouseDragHandler.rememberGrabPoint(this, entry, event.x(), event.y());
		boolean startDrag = WaypointListSelectionController.onListEntryClick(this, entry, event.x());
		if (doubleClick && !UiInputUtil.isShiftDown() && !isOverFoldControl(entry, event.x())) {
			draggingEntry = null;
			draggingActive = false;
			if (entry.waypoint.getType() == Waypoint.Type.GROUP && actions != null) {
				double[] position = mapPosition(entry.waypoint);
				actions.focus(entry.waypoint.getId(), position[0], position[1], childRevealHalfWidth(entry.waypoint));
			}
			handleListEntryDoubleClick(entry);
			return true;
		}
		if (WaypointListRules.shouldArmListDrag(startDrag, doubleClick,
			isOverFoldControl(entry, event.x()), isDragStartAllowed(entry, event.x()))) {
			draggingEntry = entry;
			draggingActive = false;
			draggingStartX = (int)event.x();
			draggingStartY = (int)event.y();
		}
		if (!isOverFoldControl(entry, event.x())) focusOnMap(entry.waypoint);
		return true;
	}

	void focusOnMap(Waypoint waypoint) {
		if (waypoint.getType() == Waypoint.Type.FOLDER || actions == null) return;
		double[] position = mapPosition(waypoint);
		actions.focus(waypoint.getId(), position[0], position[1], focusHalfWidth(waypoint));
	}

	public boolean panelMouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		if (event == null) return false;
		if (!contains(event.x(), event.y()) && draggingEntry == null) {
			return WaypointListScrollbarInput.mouseDragged(this, event);
		}
		return WaypointListMouseDragHandler.mouseDragged(this, event, deltaX, deltaY, (e, dx, dy) -> false);
	}

	public boolean panelMouseReleased(MouseButtonEvent event) {
		if (event == null) return false;
		if (backButton != null) backButton.mouseReleased(event);
		if (folderToggleButton != null) folderToggleButton.mouseReleased(event);
		if (!contains(event.x(), event.y()) && draggingEntry == null) {
			return WaypointListScrollbarInput.mouseReleased(this, event);
		}
		return WaypointListMouseDragHandler.mouseReleased(this, event, e -> false);
	}

	public boolean panelMouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		//? if >=1.20.2 {
		return contains(mouseX, mouseY) && mouseScrolled(mouseX, mouseY, deltaX, deltaY);
		//?} else {
		/*return contains(mouseX, mouseY) && mouseScrolled(mouseX, mouseY, deltaY);
		*///?}
	}

	public boolean panelKeyPressed(KeyEvent event) {
		if (event == null) return false;
		if (WaypointListTickController.refreshIfSelectionReplaced(this)) return true;
		if (event.key() == GLFW.GLFW_KEY_ESCAPE && contextMenuOpen) {
			closeContextMenu();
			return true;
		}
		if (WaypointListKeyHandler.handleSearchKey(this, event)) return true;
		return searchBox != null && searchBox.isFocused()
			&& com.wwaypoints.client.compat.InputCompat.keyPressed(searchBox, event);
	}

	public boolean panelCharTyped(CharacterEvent event) {
		return event != null && searchBox != null && searchBox.isFocused()
			&& com.wwaypoints.client.compat.InputCompat.charTyped(searchBox, event);
	}

	public String selectedWaypointIdForMap() {
		return selected != null && selected.getType() != Waypoint.Type.FOLDER ? selected.getId() : null;
	}

	public void selectWaypointForMap(String waypointId) {
		if (waypointId == null) {
			closeContextMenu();
			WaypointListSelectionController.clearMultiSelection(this);
			selectWaypoint(null);
			return;
		}
		WaypointManager manager = WaypointsClient.waypointManager;
		Waypoint waypoint = manager != null ? manager.getById(waypointId) : null;
		if (waypoint == null) return;
		closeContextMenu();
		WaypointListSelectionController.clearMultiSelection(this);
		if (nav() != null) nav().resetToRoot();
		resetFoldAnimations();
		String groupId = manager.getGroupIdForWaypoint(waypointId);
		if (groupId != null) foldedGroupIds.remove(groupId);
		for (String folderId : manager.getFolderPathForWaypoint(waypointId)) foldedFolderIds.remove(folderId);
		persistFoldedGroupsForCurrentContext();
		persistFoldedFoldersForCurrentContext();
		if (searchBox != null && !searchBox.getValue().isEmpty()) searchBox.setValue("");
		applySearchFilter();
		rebuildList();
		selectWaypoint(waypoint);
		for (int index = 0; index < listEntries.size(); index++) {
			if (!waypointId.equals(listEntries.get(index).waypoint.getId())) continue;
			ensureLayoutCache();
			int desiredTop = listTop + Math.max(0, (listHeight - listRowHeight) / 2);
			listScroll = clampListScroll(listScroll + rowTopForIndex(index) - desiredTop, (int)Math.ceil(layoutContentHeight));
			break;
		}
	}

	private double[] mapPosition(Waypoint waypoint) {
		double[] position = teleportPosition(waypoint);
		return new double[] {position[0], position[2]};
	}

	private static double focusHalfWidth(Waypoint waypoint) {
		WaypointManager manager = WaypointsClient.waypointManager;
		if (waypoint == null || manager == null) return Double.NaN;
		String groupId = waypoint.getType() == Waypoint.Type.GROUP ? waypoint.getId() : manager.getGroupIdForWaypoint(waypoint.getId());
		Waypoint group = groupId != null ? manager.getById(groupId) : null;
		if (group == null || group.getType() != Waypoint.Type.GROUP) return Double.NaN;
		double cutoff = groupCollapseDistance(group);
		if (!Double.isFinite(cutoff) || cutoff <= 0.0D) return Double.NaN;
		return waypoint.getType() == Waypoint.Type.GROUP ? cutoff * 1.20D : cutoff * 0.65D;
	}

	private static double childRevealHalfWidth(Waypoint group) {
		if (group == null || group.getType() != Waypoint.Type.GROUP) return Double.NaN;
		double cutoff = groupCollapseDistance(group);
		return Double.isFinite(cutoff) && cutoff > 0.0D ? cutoff * 0.65D : Double.NaN;
	}

	private static double groupCollapseDistance(Waypoint group) {
		double cutoff = WaypointsClient.getConfig() != null ? WaypointsClient.getConfig().groupCollapseDistance : 32.0D;
		return group != null && group.hasGroupCollapseDistanceOverride() ? group.getGroupCollapseDistanceOverride() : cutoff;
	}

	private boolean contains(double x, double y) {
		return x >= panelLeft && x < panelLeft + panelWidth && y >= panelTop && y < panelTop + panelHeight;
	}

	void renderEditStateIcon(GuiGraphics graphics, Waypoint waypoint, int rowRight, int drawY, int rowHeight, float alpha) {
		int size = 16;
		int x = rowRight - 20;
		int y = drawY + (rowHeight - size) / 2;
		if (isWaypointLockedIncludingContainers(waypoint)) {
			WaypointListRenderUtil.renderLockIcon(graphics, LOCK_ICON_TEX, x, y, size, size, waypoint.getColor(), alpha);
			return;
		}
		int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
		int rgb = waypoint != null ? waypoint.getColor() & 0xFFFFFF : 0xFFFFFF;
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, PENCIL_ICON, x, y, 0, 0, size, size, 16, 16, a << 24 | rgb);
	}

	@Override
	void openContextMenu(ListEntry entry, int mouseX, int mouseY) {
		super.openContextMenu(entry, mouseX, mouseY);
		if (!contextMenuOpen || entry == null || entry.waypoint == null || actions == null
			|| isWaypointLockedIncludingContainers(entry.waypoint)) return;
		int insertAt = 0;
		while (insertAt < contextMenuActions.size() && "Teleport".equals(contextMenuActions.get(insertAt).label)) insertAt++;
		Waypoint waypoint = entry.waypoint;
		contextMenuActions.add(insertAt, new ContextAction("Edit Waypoint", false, () -> actions.edit(waypoint.getId())));
	}

	@Override boolean canTeleportFromContextMenu() { return actions != null; }

	@Override
	void teleportToWaypoint(Waypoint waypoint) {
		if (waypoint == null || actions == null) return;
		double[] position = teleportPosition(waypoint);
		actions.teleport(waypoint.getId(), position[0], position[1], position[2]);
	}

	@Override
	void createQuickWaypointFromContext() {
		if (actions != null) actions.create();
	}

	private static double[] teleportPosition(Waypoint waypoint) {
		WaypointManager manager = WaypointsClient.waypointManager;
		double[] result = {waypoint.getX() + 0.5D, waypoint.getY() + 1.0D, waypoint.getZ() + 0.5D};
		if (manager == null) return result;
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			double[] average = new double[3];
			if (manager.clumpAverageInto(waypoint.getId(), average)) return new double[] {average[0] + 0.5D, average[1] + 1.0D, average[2] + 0.5D};
		}
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			var members = manager.getGroupMembers(waypoint.getId());
			if (members != null && !members.isEmpty()) {
				double x = 0.0D, y = 0.0D, z = 0.0D; int count = 0;
				for (Waypoint member : members) { if (member != null) { x += member.getX() + 0.5D; y += member.getY() + 1.0D; z += member.getZ() + 0.5D; count++; } }
				if (count > 0) return new double[] {x / count, y / count, z / count};
			}
		}
		return result;
	}

	public interface Actions {
		void create();
		void focus(String waypointId, double worldX, double worldZ, double targetHalfWidthBlocks);
		void teleport(String waypointId, double worldX, double standingY, double worldZ);
		void edit(String waypointId);
	}
}
