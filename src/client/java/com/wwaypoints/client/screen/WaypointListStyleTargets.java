package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import java.util.List;

final class WaypointListStyleTargets {
	private WaypointListStyleTargets() {
	}

	static Waypoint singleEditable(
		List<Waypoint> bulkSelection,
		EditCollection bulkCollection,
		boolean currentEditLocked,
		boolean bulkSelectionSupportsLabels,
		Waypoint representative,
		Waypoint selected,
		boolean selectedLockedIncludingContainers
	) {
		if (bulkSelection != null && !bulkSelection.isEmpty() && bulkCollection != null) {
			if (currentEditLocked || !bulkSelectionSupportsLabels) return null;
			return representative;
		}
		if (selected == null) return null;
		if (selectedLockedIncludingContainers) return null;
		return selected;
	}

	static Waypoint singleDisplayed(
		List<Waypoint> bulkSelection,
		EditCollection bulkCollection,
		boolean bulkSelectionSupportsLabels,
		Waypoint representative,
		Waypoint selected
	) {
		if (bulkSelection != null && !bulkSelection.isEmpty() && bulkCollection != null) {
			return bulkSelectionSupportsLabels ? representative : null;
		}
		return selected;
	}

	static List<Waypoint> editableList(
		List<Waypoint> bulkSelection,
		EditCollection bulkCollection,
		boolean currentEditLocked,
		boolean bulkSelectionSupportsLabels,
		Waypoint singleEditableTarget
	) {
		if (bulkSelection != null && !bulkSelection.isEmpty() && bulkCollection != null) {
			if (currentEditLocked || !bulkSelectionSupportsLabels) {
				return List.of();
			}
			return bulkSelection.stream()
				.filter(waypoint -> waypoint != null && waypoint.getType() != Waypoint.Type.FOLDER)
				.toList();
		}
		return singleEditableTarget != null ? List.of(singleEditableTarget) : List.of();
	}
}







