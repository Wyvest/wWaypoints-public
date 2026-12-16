package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.WaypointCreationStyle;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFileEdit;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.Mth;

final class WaypointListBlockOpacityController {
	private WaypointListBlockOpacityController() {
	}

	static void hideInlineOpacityFields(WaypointListScreen screen) {
		if (screen.fillOpacityPercentField != null) {
			WidgetVisibility.set(screen.fillOpacityPercentField, false);
			screen.fillOpacityPercentField.active = false;
		}
		if (screen.outlineOpacityPercentField != null) {
			WidgetVisibility.set(screen.outlineOpacityPercentField, false);
			screen.outlineOpacityPercentField.active = false;
		}
	}

	static void unfocusOpacityFieldsIfClickAway(WaypointListScreen screen, double mouseX, double mouseY) {
		boolean fillFocused = screen.fillOpacityPercentField != null && screen.fillOpacityPercentField.isFocused();
		boolean outlineFocused = screen.outlineOpacityPercentField != null && screen.outlineOpacityPercentField.isFocused();
		if (!fillFocused && !outlineFocused) {
			return;
		}
		boolean overFill = screen.fillOpacityPercentField != null
			&& WidgetVisibility.get(screen.fillOpacityPercentField)
			&& WaypointListRules.isMouseOverRect(mouseX, mouseY, screen.fillOpacityPercentField.getX(), screen.fillOpacityPercentField.getY(), screen.fillOpacityPercentField.getWidth(), screen.fillOpacityPercentField.getHeight());
		boolean overOutline = screen.outlineOpacityPercentField != null
			&& WidgetVisibility.get(screen.outlineOpacityPercentField)
			&& WaypointListRules.isMouseOverRect(mouseX, mouseY, screen.outlineOpacityPercentField.getX(), screen.outlineOpacityPercentField.getY(), screen.outlineOpacityPercentField.getWidth(), screen.outlineOpacityPercentField.getHeight());
		if (overFill || overOutline) {
			return;
		}
		if (screen.fillOpacityPercentField != null) {
			screen.fillOpacityPercentField.setFocused(false);
			syncOpacityPercentField(screen, screen.fillOpacityPercentField, getFillOpacityHeaderPercent(screen));
		}
		if (screen.outlineOpacityPercentField != null) {
			screen.outlineOpacityPercentField.setFocused(false);
			syncOpacityPercentField(screen, screen.outlineOpacityPercentField, getOutlineOpacityHeaderPercent(screen));
		}
		if (screen.getFocused() == screen.fillOpacityPercentField || screen.getFocused() == screen.outlineOpacityPercentField) {
			screen.setFocused(null);
		}
	}

	static void syncOpacityPercentField(WaypointListScreen screen, EditBox field, int pct) {
		if (field == null || field.isFocused()) {
			return;
		}
		String value = Integer.toString(Mth.clamp(pct, 0, 100));
		if (!value.equals(field.getValue())) {
			screen.suppressOpacityFieldUpdate = true;
			field.setValue(value);
			screen.suppressOpacityFieldUpdate = false;
		}
	}

	static void applyOpacityPercentField(WaypointListScreen screen, boolean outline, String raw) {
		if (screen.suppressOpacityFieldUpdate || raw == null) {
			return;
		}
		String trimmed = raw.trim();
		if (trimmed.endsWith("%")) {
			trimmed = trimmed.substring(0, trimmed.length() - 1);
		}
		if (trimmed.isBlank()) {
			return;
		}
		try {
			int pct = Mth.clamp(Integer.parseInt(trimmed), 0, 100);
			if (outline) {
				setOutlineOpacityHeaderPercent(screen, pct, true);
			} else {
				setFillOpacityHeaderPercent(screen, pct, true);
			}
		} catch (NumberFormatException ignored) {
			// The field filter prevents invalid input; keep this guard for paste edge cases.
		}
	}

	static boolean isMouseOverOutlineOpacityHeader(WaypointListScreen screen, double mouseX, double mouseY) {
		if (screen.outlineOpacityHeaderW <= 0 || screen.outlineOpacityHeaderH <= 0) {
			return false;
		}
		return mouseX >= screen.outlineOpacityHeaderX && mouseX <= (screen.outlineOpacityHeaderX + screen.outlineOpacityHeaderW)
			&& mouseY >= screen.outlineOpacityHeaderY && mouseY <= (screen.outlineOpacityHeaderY + screen.outlineOpacityHeaderH);
	}

	static boolean isMouseOverFillOpacityHeader(WaypointListScreen screen, double mouseX, double mouseY) {
		if (screen.fillOpacityHeaderW <= 0 || screen.fillOpacityHeaderH <= 0) {
			return false;
		}
		return mouseX >= screen.fillOpacityHeaderX && mouseX <= (screen.fillOpacityHeaderX + screen.fillOpacityHeaderW)
			&& mouseY >= screen.fillOpacityHeaderY && mouseY <= (screen.fillOpacityHeaderY + screen.fillOpacityHeaderH);
	}

	static void updateFillOpacityFromHeader(WaypointListScreen screen, double mouseY, boolean forceSave) {
		if (screen.fillOpacityHeaderH <= 0) {
			return;
		}
		double t = screen.fillOpacityHeaderW > screen.fillOpacityHeaderH
			? ((screen.opacityDragMouseX - screen.fillOpacityHeaderX) / Math.max(1.0, screen.fillOpacityHeaderW))
			: 1.0 - ((mouseY - screen.fillOpacityHeaderY) / Math.max(1.0, screen.fillOpacityHeaderH));
		int pct = Mth.clamp((int) Math.round(t * 100.0), 0, 100);
		int global = WaypointsClient.getConfig().fillOpacityPercent;
		if (UiInputUtil.isShiftDown() && Math.abs(pct - global) <= 6) {
			pct = global;
		}
		setFillOpacityHeaderPercent(screen, pct, forceSave);
	}

	static void updateOutlineOpacityFromHeader(WaypointListScreen screen, double mouseY, boolean forceSave) {
		if (screen.outlineOpacityHeaderH <= 0) {
			return;
		}
		double t = screen.outlineOpacityHeaderW > screen.outlineOpacityHeaderH
			? ((screen.opacityDragMouseX - screen.outlineOpacityHeaderX) / Math.max(1.0, screen.outlineOpacityHeaderW))
			: 1.0 - ((mouseY - screen.outlineOpacityHeaderY) / Math.max(1.0, screen.outlineOpacityHeaderH));
		int pct = Mth.clamp((int) Math.round(t * 100.0), 0, 100);
		int global = WaypointsClient.getConfig().outlineOpacityPercent;
		if (UiInputUtil.isShiftDown() && Math.abs(pct - global) <= 6) {
			pct = global;
		}
		setOutlineOpacityHeaderPercent(screen, pct, forceSave);
	}

	static boolean blockOpacityControlsEnabled(WaypointListScreen screen) {
		if (screen.isCurrentEditLocked()) {
			return false;
		}
		Waypoint.DisplayMode dm = screen.getCurrentEditDisplayMode();
		if (!dm.includesBlock()) {
			return false;
		}
		EditCollection bulkCollection = screen.currentBulkEditCollection();
		if (bulkCollection != null) {
			return screen.bulkSelectionSupportsBlocks();
		}
		Waypoint.Type type = screen.selected != null ? screen.selected.getType() : Waypoint.Type.NORMAL;
		return type != Waypoint.Type.GROUP && type != Waypoint.Type.FOLDER;
	}

	static int getFillOpacityHeaderPercent(WaypointListScreen screen) {
		int global = WaypointsClient.getConfig().fillOpacityPercent;
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor != null) {
			return anchor.hasFillOpacityPercentOverride() ? anchor.getFillOpacityPercentOverride() : global;
		}
		WaypointCreationStyle d = screen.createDraftStyle();
		return (d != null && d.fillOpacityPercent >= 0) ? d.fillOpacityPercent : global;
	}

	static int getOutlineOpacityHeaderPercent(WaypointListScreen screen) {
		int global = WaypointsClient.getConfig().outlineOpacityPercent;
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor != null) {
			return anchor.hasOutlineOpacityPercentOverride() ? anchor.getOutlineOpacityPercentOverride() : global;
		}
		WaypointCreationStyle d = screen.createDraftStyle();
		return (d != null && d.outlineOpacityPercent >= 0) ? d.outlineOpacityPercent : global;
	}

	static void setFillOpacityHeaderPercent(WaypointListScreen screen, int value, boolean forceSave) {
		int global = WaypointsClient.getConfig().fillOpacityPercent;
		int pct = Mth.clamp(value, 0, 100);
		long now = System.currentTimeMillis();
		if (screen.isBulkEditActive()) {
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoStateForEditIfNeeded("fill-opacity");
			for (Waypoint waypoint : screen.currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (pct == global) {
					waypoint.clearFillOpacityPercentOverride();
				} else {
					waypoint.setFillOpacityPercentOverride(pct);
				}
			}
			screen.lastFillOpacitySaveAtMs = saveIfDue(screen.lastFillOpacitySaveAtMs, now, forceSave);
			return;
		}
		if (screen.selected != null) {
			screen.pushUndoStateForEditIfNeeded("fill-opacity");
			if (pct == global) {
				screen.selected.clearFillOpacityPercentOverride();
			} else {
				screen.selected.setFillOpacityPercentOverride(pct);
			}
			screen.lastFillOpacitySaveAtMs = saveIfDue(screen.lastFillOpacitySaveAtMs, now, forceSave);
			return;
		}
		WaypointCreationStyle d = screen.createDraftStyle();
		if (d != null) {
			screen.createDraftStyleTouched = true;
			d.fillOpacityPercent = pct == global ? -1 : pct;
		}
	}

	static void setOutlineOpacityHeaderPercent(WaypointListScreen screen, int value, boolean forceSave) {
		int global = WaypointsClient.getConfig().outlineOpacityPercent;
		int pct = Mth.clamp(value, 0, 100);
		long now = System.currentTimeMillis();
		if (screen.isBulkEditActive()) {
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoStateForEditIfNeeded("outline-opacity");
			for (Waypoint waypoint : screen.currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (pct == global) {
					waypoint.clearOutlineOpacityPercentOverride();
				} else {
					waypoint.setOutlineOpacityPercentOverride(pct);
				}
			}
			screen.lastOutlineOpacitySaveAtMs = saveIfDue(screen.lastOutlineOpacitySaveAtMs, now, forceSave);
			return;
		}
		if (screen.selected != null) {
			screen.pushUndoStateForEditIfNeeded("outline-opacity");
			if (pct == global) {
				screen.selected.clearOutlineOpacityPercentOverride();
			} else {
				screen.selected.setOutlineOpacityPercentOverride(pct);
			}
			screen.lastOutlineOpacitySaveAtMs = saveIfDue(screen.lastOutlineOpacitySaveAtMs, now, forceSave);
			return;
		}
		WaypointCreationStyle d = screen.createDraftStyle();
		if (d != null) {
			screen.createDraftStyleTouched = true;
			d.outlineOpacityPercent = pct == global ? -1 : pct;
		}
	}

	private static long saveIfDue(long previous, long now, boolean force) {
		if (!force && now - previous <= 250L) {
			WaypointFileEdit.notePendingEdit();
			return previous;
		}
		WaypointsClient.saveWaypoints();
		return now;
	}
}
