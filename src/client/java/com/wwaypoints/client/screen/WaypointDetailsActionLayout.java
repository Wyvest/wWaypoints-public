package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class WaypointDetailsActionLayout {
	private WaypointDetailsActionLayout() {
	}

	static void applyTopFieldsBeforeNameSync(Controls controls, State state) {
		boolean showCoords = showCoords(state.bulkEditing(), state.selectedType());
		boolean coordsEditable = coordsEditable(state.bulkEditing(), state.selectedType());
		controls.xField().visible = showCoords;
		controls.yField().visible = showCoords;
		controls.zField().visible = showCoords;
		controls.xField().active = showCoords && coordsEditable && !state.selectionLocked();
		controls.yField().active = showCoords && coordsEditable && !state.selectionLocked();
		controls.zField().active = showCoords && coordsEditable && !state.selectionLocked();
		if (controls.copyCoordsButton() != null) {
			boolean showCopy = (!state.hasSelection() && !state.bulkEditing() && state.validCoords())
				|| (state.hasSelection()
					&& !state.multiEditing()
					&& (state.selectedType() == Waypoint.Type.NORMAL || state.selectedType() == Waypoint.Type.CLUMP));
			controls.copyCoordsButton().visible = showCopy;
			controls.copyCoordsButton().active = showCopy;
		}
		controls.nameField().visible = !state.multiEditing() || state.bulkEditing();
		controls.nameField().active = controls.nameField().visible && !state.selectionLocked();
	}

	static void applyTopFieldsAfterNameSync(Controls controls, State state) {
		layoutTopEditFields(controls, showCoords(state.bulkEditing(), state.selectedType()), state.groupOrFolderSelected());
		if (controls.waypointVisibleToggle() != null) {
			controls.waypointVisibleToggle().visible = state.hasSelection() || state.bulkEditing();
			controls.waypointVisibleToggle().active = controls.waypointVisibleToggle().visible && !state.selectionLocked();
		}
	}

	static void applyActionButtons(Controls controls, State state) {
		int btnH = controls.createButton() != null ? controls.createButton().getHeight() : 20;
		if (state.hasSelection() || state.bulkEditing() || state.multiEditing()) {
			ActionButtonLayout layout = actionButtonLayout(
				state.windowLeft() + state.windowWidth() - 16,
				state.ownedSharedFolder()
			);
			controls.createButton().setMessage(Component.literal("New Waypoint"));
			controls.createButton().active = false;
			controls.createButton().visible = false;
			controls.deleteButton().visible = true;
			controls.deleteButton().active = state.bulkEditing() || !state.selectionLocked();
			controls.deleteButton().setX(layout.deleteX());
			controls.deleteButton().setY(state.windowTop() + state.windowHeight() - 30);
			controls.deleteButton().setWidth(layout.deleteWidth());
			CompatWidget.setHeight(controls.deleteButton(), btnH);
			if (controls.stopSharingButton() != null) {
				controls.stopSharingButton().visible = state.ownedSharedFolder();
				controls.stopSharingButton().active = state.ownedSharedFolder();
				controls.stopSharingButton().setX(layout.shareX());
				controls.stopSharingButton().setY(state.windowTop() + state.windowHeight() - 30);
				controls.stopSharingButton().setWidth(layout.shareWidth());
				CompatWidget.setHeight(controls.stopSharingButton(), btnH);
			}
			if (controls.shareButton() != null) {
				boolean shareable = state.sharedFolder() || state.shareableSelection();
				controls.shareButton().visible = shareable;
				controls.shareButton().active = shareable;
				controls.shareButton().setMessage(Component.literal(sharingActionLabel(state.sharedFolder())));
				controls.shareButton().setX(layout.shareX());
				controls.shareButton().setY(state.windowTop() + state.windowHeight() - 30);
				controls.shareButton().setWidth(layout.shareWidth());
				CompatWidget.setHeight(controls.shareButton(), btnH);
			}
		} else {
			controls.createButton().setMessage(Component.literal("Create Waypoint"));
			controls.createButton().active = state.validCoords() && state.anyEnabled();
			controls.createButton().visible = true;
			controls.deleteButton().visible = false;
			controls.deleteButton().active = false;
			if (controls.shareButton() != null) {
				controls.shareButton().visible = false;
				controls.shareButton().active = false;
			}
			if (controls.stopSharingButton() != null) {
				controls.stopSharingButton().visible = false;
				controls.stopSharingButton().active = false;
			}
			// Share the footer row with Cancel, like Delete/Done in edit mode.
			ActionButtonLayout layout = actionButtonLayout(state.windowLeft() + state.windowWidth() - 16, false);
			controls.createButton().setX(state.detailsLeft());
			if (controls.closeButton() != null) {
				controls.createButton().setY(controls.closeButton().getY());
				controls.createButton().setWidth(Math.max(40, layout.closeX() - 6 - state.detailsLeft()));
			} else {
				controls.createButton().setWidth(state.detailsWidth());
			}
		}
		if (controls.closeButton() != null) {
			ActionButtonLayout layout = actionButtonLayout(
				state.windowLeft() + state.windowWidth() - 16,
				state.ownedSharedFolder()
			);
			controls.closeButton().setX(layout.closeX());
			controls.closeButton().setWidth(layout.closeWidth());
			controls.closeButton().setMessage(Component.literal(state.hasSelection() || state.bulkEditing() ? "Done" : "Cancel"));
		}
	}

	static ActionButtonLayout actionButtonLayout(int right, boolean ownedSharedFolder) {
		int closeWidth = 80;
		int deleteWidth = ownedSharedFolder ? 104 : 80;
		int shareWidth = 80;
		int closeX = right - closeWidth;
		int deleteX = closeX - 6 - deleteWidth;
		int shareX = deleteX - 6 - shareWidth;
		return new ActionButtonLayout(deleteX, deleteWidth, shareX, shareWidth, closeX, closeWidth);
	}

	private static boolean showCoords(boolean bulkEditing, Waypoint.Type selectedType) {
		return !bulkEditing && (selectedType == null || selectedType == Waypoint.Type.NORMAL || selectedType == Waypoint.Type.CLUMP);
	}

	static String sharingActionLabel(boolean sharedFolder) {
		return sharedFolder ? "Invite" : "Send";
	}

	private static boolean coordsEditable(boolean bulkEditing, Waypoint.Type selectedType) {
		return !bulkEditing && (selectedType == null || selectedType == Waypoint.Type.NORMAL);
	}

	private static void layoutTopEditFields(Controls controls, boolean showCoords, boolean groupOrFolderSelected) {
		if (controls.nameField() == null) {
			return;
		}
		NameFieldLayout layout = nameFieldLayout(
			controls.detailsLeft(),
			controls.detailsWidth(),
			controls.baseNameFieldX(),
			controls.baseNameFieldW(),
			controls.nameField().getX(),
			showCoords,
			groupOrFolderSelected,
			controls.xField() != null
		);
		controls.nameField().setX(layout.x());
		controls.nameField().setWidth(layout.width());
		alignCoordinatesToCopyButton(controls, showCoords && !groupOrFolderSelected);
	}

	/** Without Copy Coords, slide X/Y/Z to the row's right edge so the row stays filled. */
	private static void alignCoordinatesToCopyButton(Controls controls, boolean showCoords) {
		AbstractWidget copy = controls.copyCoordsButton();
		EditBox x = controls.xField(), y = controls.yField(), z = controls.zField();
		if (!showCoords || copy == null || x == null || y == null || z == null) return;
		// Stacked compact layouts put coordinates on their own row; leave those alone.
		if (x.getY() != controls.nameField().getY() || copy.getY() != x.getY()) return;
		int gap = Math.max(0, y.getX() - x.getX() - x.getWidth());
		int right = copy.visible ? copy.getX() - gap : copy.getX() + copy.getWidth();
		int coordW = z.getWidth();
		z.setX(right - coordW);
		y.setX(z.getX() - gap - coordW);
		x.setX(y.getX() - gap - coordW);
		controls.nameField().setWidth(Math.max(40, x.getX() - gap - controls.nameField().getX()));
	}

	static NameFieldLayout nameFieldLayout(
		int detailsLeft,
		int detailsWidth,
		int baseNameFieldX,
		int baseNameFieldW,
		int currentNameX,
		boolean showCoords,
		boolean groupOrFolderSelected,
		boolean hasCoordFields
	) {
		int nameX = baseNameFieldX > 0 ? baseNameFieldX : currentNameX;
		int rightPad = Math.max(0, nameX - detailsLeft);
		if (!showCoords || groupOrFolderSelected || !hasCoordFields) {
			return new NameFieldLayout(nameX, Math.max(40, detailsWidth - rightPad * 2));
		}
		return new NameFieldLayout(nameX, Math.max(40, baseNameFieldW > 0 ? baseNameFieldW : detailsWidth - rightPad * 2));
	}

	record NameFieldLayout(int x, int width) {
	}

	record ActionButtonLayout(int deleteX, int deleteWidth, int shareX, int shareWidth, int closeX, int closeWidth) {
	}

	record Controls(
		EditBox nameField,
		EditBox xField,
		EditBox yField,
		EditBox zField,
		AbstractWidget copyCoordsButton,
		ToggleRowWidget waypointVisibleToggle,
		AbstractWidget createButton,
		AbstractWidget deleteButton,
		AbstractWidget shareButton,
		AbstractWidget stopSharingButton,
		AbstractWidget closeButton,
		int detailsLeft,
		int detailsWidth,
		int baseNameFieldX,
		int baseNameFieldW
	) {
	}

	record State(
		boolean hasSelection,
		boolean bulkEditing,
		boolean multiEditing,
		Waypoint.Type selectedType,
		boolean selectionLocked,
		boolean groupOrFolderSelected,
		boolean validCoords,
		boolean anyEnabled,
		boolean sharedFolder,
		boolean ownedSharedFolder,
		boolean shareableSelection,
		int windowLeft,
		int windowTop,
		int windowWidth,
		int windowHeight,
		int detailsLeft,
		int detailsWidth
	) {
	}
}







