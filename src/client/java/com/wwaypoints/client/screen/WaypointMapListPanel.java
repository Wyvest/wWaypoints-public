package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** The real wWaypoints tree/list rendered without its editor pane for map embedding. */
public final class WaypointMapListPanel extends WaypointListScreen {
	static final int EDIT_ZONE_WIDTH = 24;
	static final Identifier PENCIL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/pencil2.png");
	private final Actions actions;
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	private Waypoint contextWaypoint;
	private int contextX;
	private int contextY;
	private int contextWidth;
	private static final int CONTEXT_PADDING = 4;
	private static final int CONTEXT_ROW_HEIGHT = 22;
	private static final int CONTEXT_ROWS = 2;
	private static final int HEADER_CONTROL_HEIGHT = 20;
	private static final int HEADER_CONTROL_GAP = 4;

	public WaypointMapListPanel(Actions actions) {
		super(null, null, null, false);
		this.actions = actions;
	}

	public void initialize(int screenWidth, int screenHeight) {
		init(screenWidth, screenHeight);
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
		layoutRowTops = null;
	}

	private void layoutHeaderControls() {
		if (backButton == null || folderToggleButton == null || searchBox == null) return;
		int y = panelTop + 27;
		int buttonWidth = HEADER_CONTROL_HEIGHT;
		backButton.visible = true;
		backButton.setX(listLeft);
		backButton.setY(y);
		backButton.setWidth(buttonWidth);
		folderToggleButton.setX(listLeft + buttonWidth + HEADER_CONTROL_GAP);
		folderToggleButton.setY(y);
		folderToggleButton.setWidth(buttonWidth);
		int toggleSpace = folderToggleButton.visible ? buttonWidth + HEADER_CONTROL_GAP : 0;
		int searchX = listLeft + buttonWidth + HEADER_CONTROL_GAP + toggleSpace;
		SearchEditBoxFactory.setBounds(searchBox, searchX, y, Math.max(40, listLeft + listWidth - searchX), HEADER_CONTROL_HEIGHT);
		searchBox.visible = true;
		if (dimensionButton != null) dimensionButton.visible = false;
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
		graphics.renderOutline(panelLeft, panelTop, panelWidth, panelHeight, UiTheme.ACCENT);
		graphics.drawString(screenFont(), Component.literal("Waypoints"), panelLeft + 9, panelTop + 8, UiTheme.TEXT, false);
		backButton.render(graphics, mouseX, mouseY, delta);
		if (folderToggleButton.visible) folderToggleButton.render(graphics, mouseX, mouseY, delta);
		searchBox.render(graphics, mouseX, mouseY, delta);
		WaypointListDetailsRenderCoordinator.renderFolderToggleIcon(this, graphics);
		renderList(graphics, mouseX, mouseY);
		WaypointListScrollbarRenderer.render(graphics, layoutContentHeight, listScrollPadding, listHeight, listLeft, listWidth, listTop, listScroll);
		ListEntry hovered = entryAt(mouseX, mouseY);
		if (hovered != null && mouseX >= listLeft + listWidth - EDIT_ZONE_WIDTH) {
			graphics.setTooltipForNextFrame(Component.literal("Edit waypoint"), tooltipMouseX, tooltipMouseY);
		} else if (backButton.isMouseOver(mouseX, mouseY)) {
			graphics.setTooltipForNextFrame(Component.literal("Back"), tooltipMouseX, tooltipMouseY);
		} else if (folderToggleButton.visible && folderToggleButton.isMouseOver(mouseX, mouseY)) {
			String label = folderToggleButton.active ? (isFolderToggleOpen() ? "Close all" : "Open all") : (hasFolderToggleTargets() ? "Search is active" : "No folders or groups");
			graphics.setTooltipForNextFrame(Component.literal(label), tooltipMouseX, tooltipMouseY);
		}
		renderMapContextMenu(graphics, mouseX, mouseY);
	}

	public boolean panelMouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		if (contextWaypoint != null) {
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleMapContextClick(event.x(), event.y())) return true;
			if (!isOverMapContext(event.x(), event.y())) {
				closeMapContextMenu();
				if (!contains(event.x(), event.y())) return true;
			} else {
				return true;
			}
		}
		if (!contains(event.x(), event.y())) return false;
		layoutHeaderControls();
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && searchBox.isMouseOver(event.x(), event.y())) {
			searchBox.setFocused(true);
			searchBox.mouseClicked(event, doubleClick);
			return true;
		}
		searchBox.setFocused(false);
		if (backButton.mouseClicked(event, doubleClick)
			|| (folderToggleButton.visible && folderToggleButton.mouseClicked(event, doubleClick))) return true;
		if (event.y() < listTop) return true;
		ListEntry entry = entryAt(event.x(), event.y());
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			if (entry != null && entry.waypoint != null) {
				WaypointListSelectionController.onListEntryClick(this, entry, event.x());
				openMapContextMenu(entry.waypoint, (int)event.x(), (int)event.y());
			}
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
			if (actions != null) actions.edit(entry.waypoint.getId());
			return true;
		}
		boolean startDrag = WaypointListSelectionController.onListEntryClick(this, entry, event.x());
		if (doubleClick && !UiInputUtil.isShiftDown() && !isOverFoldControl(entry, event.x())) {
			draggingEntry = null;
			draggingActive = false;
			handleListEntryDoubleClick(entry);
			return true;
		}
		if (startDrag && !doubleClick && isDragStartAllowed(entry, event.x())) {
			draggingEntry = entry;
			draggingActive = false;
			draggingStartX = (int)event.x();
			draggingStartY = (int)event.y();
		}
		if (!isOverFoldControl(entry, event.x()) && entry.waypoint.getType() != Waypoint.Type.FOLDER && actions != null) {
			double[] position = mapPosition(entry.waypoint);
			actions.focus(entry.waypoint.getId(), position[0], position[1], focusHalfWidth(entry.waypoint));
		}
		return true;
	}

	public boolean panelMouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		if (event == null || (!contains(event.x(), event.y()) && draggingEntry == null)) return false;
		return WaypointListMouseDragHandler.mouseDragged(this, event, deltaX, deltaY, (e, dx, dy) -> false);
	}

	public boolean panelMouseReleased(MouseButtonEvent event) {
		if (event == null || (!contains(event.x(), event.y()) && draggingEntry == null)) return false;
		if (backButton != null) backButton.mouseReleased(event);
		if (folderToggleButton != null) folderToggleButton.mouseReleased(event);
		return WaypointListMouseDragHandler.mouseReleased(this, event, e -> false);
	}

	public boolean panelMouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		return contains(mouseX, mouseY) && mouseScrolled(mouseX, mouseY, deltaX, deltaY);
	}

	public boolean panelKeyPressed(KeyEvent event) {
		return event != null && searchBox != null && searchBox.isFocused() && searchBox.keyPressed(event);
	}

	public boolean panelCharTyped(CharacterEvent event) {
		return event != null && searchBox != null && searchBox.isFocused() && searchBox.charTyped(event);
	}

	public String selectedWaypointIdForMap() {
		return selected != null && selected.getType() != Waypoint.Type.FOLDER ? selected.getId() : null;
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
		double cutoff = WaypointsClient.getConfig() != null ? WaypointsClient.getConfig().groupCollapseDistance : 32.0D;
		if (group.hasGroupCollapseDistanceOverride()) cutoff = group.getGroupCollapseDistanceOverride();
		if (!Double.isFinite(cutoff) || cutoff <= 0.0D) return Double.NaN;
		return waypoint.getType() == Waypoint.Type.GROUP ? cutoff * 1.20D : cutoff * 0.65D;
	}

	private boolean contains(double x, double y) {
		return x >= panelLeft && x < panelLeft + panelWidth && y >= panelTop && y < panelTop + panelHeight;
	}

	void renderPencil(GuiGraphics graphics, Waypoint waypoint, int rowRight, int drawY, int rowHeight, float alpha) {
		int size = 16;
		int x = rowRight - 20;
		int y = drawY + (rowHeight - size) / 2;
		int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
		int rgb = waypoint != null ? waypoint.getColor() & 0xFFFFFF : 0xFFFFFF;
		graphics.blit(RenderPipelines.GUI_TEXTURED, PENCIL_ICON, x, y, 0, 0, size, size, 16, 16, a << 24 | rgb);
	}

	private void openMapContextMenu(Waypoint waypoint, int anchorX, int anchorY) {
		contextWaypoint = waypoint;
		contextWidth = Math.max(132, screenFont().width("Edit Waypoint") + 18);
		int height = CONTEXT_PADDING * 2 + CONTEXT_ROW_HEIGHT * CONTEXT_ROWS;
		contextX = Mth.clamp(anchorX, panelLeft + 5, Math.max(panelLeft + 5, panelLeft + panelWidth - contextWidth - 5));
		contextY = Mth.clamp(anchorY, panelTop + 5, Math.max(panelTop + 5, panelTop + panelHeight - height - 5));
	}

	private void closeMapContextMenu() {
		contextWaypoint = null;
	}

	private boolean handleMapContextClick(double mouseX, double mouseY) {
		int row = mapContextRowAt(mouseX, mouseY);
		if (row < 0) return false;
		Waypoint waypoint = contextWaypoint;
		closeMapContextMenu();
		if (waypoint == null) return true;
		if (row == 0 && actions != null) {
			double[] position = teleportPosition(waypoint);
			actions.teleport(waypoint.getId(), position[0], position[1], position[2]);
		} else if (row == 1 && actions != null) {
			actions.edit(waypoint.getId());
		}
		return true;
	}

	private boolean isOverMapContext(double mouseX, double mouseY) {
		return contextWaypoint != null && mouseX >= contextX && mouseX < contextX + contextWidth
			&& mouseY >= contextY && mouseY < contextY + CONTEXT_PADDING * 2 + CONTEXT_ROW_HEIGHT * CONTEXT_ROWS;
	}

	private int mapContextRowAt(double mouseX, double mouseY) {
		if (!isOverMapContext(mouseX, mouseY)
			|| mouseY < contextY + CONTEXT_PADDING
			|| mouseY >= contextY + CONTEXT_PADDING + CONTEXT_ROW_HEIGHT * CONTEXT_ROWS) return -1;
		return (int)((mouseY - contextY - CONTEXT_PADDING) / CONTEXT_ROW_HEIGHT);
	}

	private void renderMapContextMenu(GuiGraphics graphics, int mouseX, int mouseY) {
		if (contextWaypoint == null) return;
		int height = CONTEXT_PADDING * 2 + CONTEXT_ROW_HEIGHT * CONTEXT_ROWS;
		graphics.fill(contextX, contextY, contextX + contextWidth, contextY + height, UiTheme.POPUP_PANEL_BG);
		String[] labels = {"Teleport", "Edit Waypoint"};
		int hovered = mapContextRowAt(mouseX, mouseY);
		for (int row = 0; row < labels.length; row++) {
			int rowY = contextY + CONTEXT_PADDING + row * CONTEXT_ROW_HEIGHT;
			if (row == hovered) graphics.fill(contextX + 1, rowY, contextX + contextWidth - 1, rowY + CONTEXT_ROW_HEIGHT, UiTheme.CONTROL_BG_HOVER);
			graphics.drawString(screenFont(), Component.literal(labels[row]), contextX + 8, rowY + 7, UiTheme.TEXT, false);
			if (row < labels.length - 1) graphics.hLine(contextX + 1, contextX + contextWidth - 2, rowY + CONTEXT_ROW_HEIGHT - 1, UiTheme.PANEL_BORDER);
		}
		graphics.renderOutline(contextX, contextY, contextWidth, height, UiTheme.ACCENT);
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
		void focus(String waypointId, double worldX, double worldZ, double targetHalfWidthBlocks);
		void teleport(String waypointId, double worldX, double standingY, double worldZ);
		void edit(String waypointId);
	}
}
