package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.SharingEditAttribution;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Places synchronized last-writer attribution beside the selected item's name. */
final class WaypointSharingAttributionPresenter {
	private static final int FACE_SIZE = 18;
	private static final int NAME_INSET = 24;

	private WaypointSharingAttributionPresenter() { }

	static void applyNameLayout(WaypointListScreen screen) {
		if (screen == null || screen.nameField == null || attribution(screen) == null) return;
		WaypointDetailsActionLayout.NameFieldLayout base = baseNameLayout(screen);
		screen.nameField.setX(base.x() + NAME_INSET);
		screen.nameField.setWidth(Math.max(40, base.width() - NAME_INSET));
	}

	static void render(WaypointListScreen screen, GuiGraphics graphics) {
		SharingEditAttribution.Attribution attribution = attribution(screen);
		if (attribution == null || screen.nameField == null || !WidgetVisibility.get(screen.nameField)) return;
		// Attribution can arrive between layout passes. Apply the idempotent inset now so
		// the head and name field move together on the first frame that shows it.
		applyNameLayout(screen);
		int x = screen.nameField.getX() - NAME_INSET;
		int y = screen.nameField.getY() + Math.max(0, (screen.nameField.getHeight() - FACE_SIZE) / 2);
		SharePlayerFace.render(graphics, attribution.editor(), x, y, FACE_SIZE);
	}

	static boolean renderTooltip(WaypointListScreen screen, GuiGraphics graphics,
		int mouseX, int mouseY, int tooltipMouseX, int tooltipMouseY) {
		SharingEditAttribution.Attribution attribution = attribution(screen);
		if (attribution == null || screen.nameField == null || !WidgetVisibility.get(screen.nameField)) return false;
		int left = screen.nameField.getX() - NAME_INSET;
		int top = screen.nameField.getY() + Math.max(0, (screen.nameField.getHeight() - FACE_SIZE) / 2);
		int right = left + FACE_SIZE;
		int bottom = top + FACE_SIZE;
		if (mouseX < left || mouseX > right || mouseY < top || mouseY > bottom) return false;
		com.wwaypoints.client.compat.GuiCompat.tooltip(graphics,
			Component.literal(attribution.editor() + " — " + attribution.action()), tooltipMouseX, tooltipMouseY);
		return true;
	}

	private static WaypointDetailsActionLayout.NameFieldLayout baseNameLayout(WaypointListScreen screen) {
		boolean bulkEditing = screen.currentBulkEditCollection() != null;
		com.wwaypoints.client.Waypoint.Type type = screen.selected != null ? screen.selected.getType() : null;
		boolean showCoords = !bulkEditing && (type == null || type == com.wwaypoints.client.Waypoint.Type.NORMAL
			|| type == com.wwaypoints.client.Waypoint.Type.CLUMP);
		boolean groupOrFolder = type == com.wwaypoints.client.Waypoint.Type.GROUP
			|| type == com.wwaypoints.client.Waypoint.Type.FOLDER;
		return WaypointDetailsActionLayout.nameFieldLayout(
			screen.detailsLeft,
			screen.detailsWidth,
			screen.baseNameFieldX,
			screen.baseNameFieldW,
			screen.nameField.getX(),
			showCoords,
			groupOrFolder,
			screen.xField != null
		);
	}

	private static SharingEditAttribution.Attribution attribution(WaypointListScreen screen) {
		if (screen == null || screen.selected == null || screen.multiSelectedIds.size() > 1) return null;
		String id = screen.selected.getId();
		WaypointSharingService.SharedFolderInfo folder = WaypointSharingService.get().containingSharedFolderFor(screen.selected);
		boolean durableMember = folder != null && !id.equals(folder.localFolderId());
		PartySyncService.Info party = PartySyncService.get().snapshot();
		boolean partyMember = party.present() && !id.equals(party.localFolderId())
			&& PartySyncService.get().transientWaypointIds().contains(id);
		return durableMember || partyMember ? SharingEditAttribution.get(id) : null;
	}
}
