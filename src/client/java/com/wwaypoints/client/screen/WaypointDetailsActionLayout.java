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
		if (state.hasSelection() || state.bulkEditing()) {
			controls.createButton().setMessage(Component.literal("New Waypoint"));
			controls.createButton().active = false;
			controls.createButton().visible = false;
			controls.deleteButton().visible = true;
			controls.deleteButton().active = state.bulkEditing() || !state.selectionLocked();
			controls.deleteButton().setX(state.windowLeft() + state.windowWidth() - 16 - 166);
			controls.deleteButton().setY(state.windowTop() + state.windowHeight() - 30);
			controls.deleteButton().setWidth(80);
			controls.deleteButton().setHeight(btnH);
		} else {
			controls.createButton().setMessage(Component.literal("Create Waypoint"));
			controls.createButton().active = state.validCoords() && state.anyEnabled();
			controls.createButton().visible = true;
			controls.deleteButton().visible = false;
			controls.deleteButton().active = false;
			controls.createButton().setX(state.detailsLeft());
			controls.createButton().setWidth(state.detailsWidth());
		}
		if (controls.closeButton() != null) {
			controls.closeButton().setMessage(Component.literal(state.hasSelection() || state.bulkEditing() ? "Done" : "Cancel"));
		}
	}

	private static boolean showCoords(boolean bulkEditing, Waypoint.Type selectedType) {
		return !bulkEditing && (selectedType == null || selectedType == Waypoint.Type.NORMAL || selectedType == Waypoint.Type.CLUMP);
	}

	private static boolean coordsEditable(boolean bulkEditing, Waypoint.Type selectedType) {
		return !bulkEditing && (selectedType == null || selectedType == Waypoint.Type.NORMAL);
	}

	private static void layoutTopEditFields(Controls controls, boolean showCoords, boolean groupOrFolderSelected) {
		if (controls.nameField() == null) {
			return;
		}
		int nameX = controls.baseNameFieldX() > 0 ? controls.baseNameFieldX() : controls.nameField().getX();
		int rightPad = Math.max(0, nameX - controls.detailsLeft());
		if (!showCoords || groupOrFolderSelected || controls.xField() == null) {
			controls.nameField().setX(nameX);
			controls.nameField().setWidth(Math.max(40, controls.detailsWidth() - rightPad * 2));
			return;
		}
		controls.nameField().setX(nameX);
		controls.nameField().setWidth(Math.max(40, controls.baseNameFieldW() > 0 ? controls.baseNameFieldW() : controls.nameField().getWidth()));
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
		int windowLeft,
		int windowTop,
		int windowWidth,
		int windowHeight,
		int detailsLeft,
		int detailsWidth
	) {
	}
}







