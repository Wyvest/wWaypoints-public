package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The real wWaypoints tree/list rendered without its editor pane for map embedding. */
public final class WaypointMapListPanel extends WaypointListScreen {
	static final int EDIT_ZONE_WIDTH = 24;
	static final Identifier PENCIL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/pencil2.png");
	private final Actions actions;
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;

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
		listTop = panelTop + 28;
		listWidth = Math.max(1, panelWidth - 14);
		listHeight = Math.max(1, panelHeight - 35);
		windowLeft = panelLeft;
		windowTop = panelTop;
		windowWidth = panelWidth;
		windowHeight = panelHeight;
		layoutRowTops = null;
	}

	public void renderPanel(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		graphics.fill(panelLeft + 3, panelTop + 4, panelLeft + panelWidth + 3, panelTop + panelHeight + 4, 0x70000000);
		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, UiTheme.POPUP_PANEL_BG);
		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 24, UiTheme.POPUP_HEADER_BG);
		graphics.renderOutline(panelLeft, panelTop, panelWidth, panelHeight, UiTheme.ACCENT);
		graphics.drawString(screenFont(), Component.literal("Waypoints"), panelLeft + 9, panelTop + 8, UiTheme.TEXT, false);
		renderList(graphics, mouseX, mouseY);
		WaypointListScrollbarRenderer.render(graphics, layoutContentHeight, listScrollPadding, listHeight, listLeft, listWidth, listTop, listScroll);
		ListEntry hovered = entryAt(mouseX, mouseY);
		if (hovered != null && mouseX >= listLeft + listWidth - EDIT_ZONE_WIDTH) {
			graphics.setTooltipForNextFrame(Component.literal("Edit waypoint"), mouseX, mouseY);
		}
	}

	public boolean panelMouseClicked(MouseButtonEvent event) {
		if (event == null || event.button() != 0 || !contains(event.x(), event.y())) return false;
		ListEntry entry = entryAt(event.x(), event.y());
		if (entry == null || entry.waypoint == null) return true;
		if (event.x() >= listLeft + listWidth - EDIT_ZONE_WIDTH) {
			if (actions != null) actions.edit(entry.waypoint.getId());
			return true;
		}
		if (isOverFoldControl(entry, event.x())) {
			WaypointListSelectionController.onListEntryClick(this, entry, event.x());
			return true;
		}
		if (actions != null) {
			double[] position = mapPosition(entry.waypoint);
			actions.focus(entry.waypoint.getId(), position[0], position[1]);
		}
		return true;
	}

	public boolean panelMouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		return contains(mouseX, mouseY) && mouseScrolled(mouseX, mouseY, deltaX, deltaY);
	}

	private double[] mapPosition(Waypoint waypoint) {
		WaypointManager manager = WaypointsClient.waypointManager;
		double[] result = {waypoint.getX() + 0.5D, waypoint.getZ() + 0.5D};
		if (manager == null) return result;
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			double[] average = new double[3];
			if (manager.clumpAverageInto(waypoint.getId(), average)) return new double[] {average[0] + 0.5D, average[2] + 0.5D};
		}
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			var members = manager.getGroupMembers(waypoint.getId());
			if (members != null && !members.isEmpty()) {
				double x = 0.0D, z = 0.0D; int count = 0;
				for (Waypoint member : members) { if (member != null) { x += member.getX() + 0.5D; z += member.getZ() + 0.5D; count++; } }
				if (count > 0) return new double[] {x / count, z / count};
			}
		}
		return result;
	}

	private boolean contains(double x, double y) {
		return x >= panelLeft && x < panelLeft + panelWidth && y >= panelTop && y < panelTop + panelHeight;
	}

	void renderPencil(GuiGraphics graphics, int rowRight, int drawY, int rowHeight, float alpha) {
		int size = 14;
		int x = rowRight - 19;
		int y = drawY + (rowHeight - size) / 2;
		int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
		graphics.blit(RenderPipelines.GUI_TEXTURED, PENCIL_ICON, x, y, 0, 0, size, size, size, size, a << 24 | 0xFFFFFF);
	}

	public interface Actions {
		void focus(String waypointId, double worldX, double worldZ);
		void edit(String waypointId);
	}
}
