package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointCoordinateClipboardParser;
import net.minecraft.client.gui.components.EditBox;

/**
 * Coordinates of the selected waypoint that cannot be saved yet, such as a lone minus sign.
 * Rebuilding the window or replacing the row fills the fields again and would drop that text.
 */
final class WaypointListCoordinateDraft {
	private WaypointListCoordinateDraft() {
	}

	record Texts(String x, String y, String z) {
		static Texts of(Waypoint waypoint) {
			return new Texts(Integer.toString(waypoint.getX()),
				waypoint.isDynamicY() ? waypoint.getDynamicYLabel() : Integer.toString(waypoint.getY()),
				Integer.toString(waypoint.getZ()));
		}

		boolean complete() {
			return number(x) != null && (number(y) != null || offset(y) != null) && number(z) != null;
		}
	}

	/** What the fields showed when they were last filled, or last saved by typing. */
	record Filled(WaypointUndoHistoryStore.Context context, String waypointId, Texts texts) {
	}

	record Draft(Filled filled, Texts typed, int cursorX, int cursorY, int cursorZ) {
	}

	/** Call after the fields were filled from the selected waypoint. */
	static void noteFilled(WaypointListScreen screen) {
		Waypoint selected = screen.selected;
		screen.filledCoordinates = selected != null && selected.getType() == Waypoint.Type.NORMAL
			? new Filled(WaypointUndoHistoryStore.currentContext(), selected.getId(), Texts.of(selected)) : null;
	}

	/** Call after an edit. A coordinate that now matches the waypoint was saved. */
	static void noteEdited(WaypointListScreen screen) {
		Filled filled = screen.filledCoordinates;
		if (filled == null || screen.suppressFieldUpdates || !belongsToSelection(screen, filled) || !fieldsReady(screen)) return;
		screen.filledCoordinates = new Filled(filled.context(), filled.waypointId(),
			afterEdit(typed(screen), filled.texts(), Texts.of(screen.selected)));
	}

	static Draft capture(WaypointListScreen screen) {
		Filled filled = screen.filledCoordinates;
		if (filled == null || !belongsToSelection(screen, filled) || !fieldsReady(screen)) return null;
		Texts typed = typed(screen);
		return typed.complete() ? null : new Draft(filled, typed, screen.xField.getCursorPosition(),
			screen.yField.getCursorPosition(), screen.zField.getCursorPosition());
	}

	/** Does nothing unless the same waypoint was filled in again since the draft was captured. */
	static void restore(WaypointListScreen screen, Draft draft) {
		if (draft == null || screen.filledCoordinates == draft.filled() || !belongsToSelection(screen, draft.filled())
			|| !fieldsReady(screen) || screen.isSelectedLockedIncludingContainers()) return;
		Texts texts = merge(draft.typed(), draft.filled().texts(), Texts.of(screen.selected));
		boolean suppressed = screen.suppressFieldUpdates;
		screen.suppressFieldUpdates = true;
		put(screen.xField, texts.x(), draft.cursorX());
		put(screen.yField, texts.y(), draft.cursorY());
		put(screen.zField, texts.z(), draft.cursorZ());
		screen.suppressFieldUpdates = suppressed;
	}

	/** Typed text returns only where the waypoint still has the value it replaced, and only while something is unfinished. */
	static Texts merge(Texts typed, Texts filled, Texts saved) {
		Texts merged = new Texts(
			keepsTyped(typed.x(), filled.x(), saved.x()) ? typed.x() : saved.x(),
			keepsTyped(typed.y(), filled.y(), saved.y()) ? typed.y() : saved.y(),
			keepsTyped(typed.z(), filled.z(), saved.z()) ? typed.z() : saved.z());
		return merged.complete() ? saved : merged;
	}

	static Texts afterEdit(Texts typed, Texts filled, Texts saved) {
		return new Texts(
			same(typed.x(), saved.x()) ? saved.x() : filled.x(),
			same(typed.y(), saved.y()) ? saved.y() : filled.y(),
			same(typed.z(), saved.z()) ? saved.z() : filled.z());
	}

	private static boolean keepsTyped(String typed, String filled, String saved) {
		return !same(typed, filled) && same(filled, saved);
	}

	private static boolean same(String first, String second) {
		if (first.equals(second)) return true;
		Integer number = number(first);
		if (number != null) return number.equals(number(second));
		Double offset = offset(first);
		return offset != null && offset.equals(offset(second));
	}

	private static Integer number(String text) {
		try {
			return Integer.valueOf(text.trim());
		} catch (NumberFormatException ignored) {
			return null;
		}
	}

	private static Double offset(String text) {
		return WaypointCoordinateClipboardParser.parseDynamicYOffset(text);
	}

	private static boolean belongsToSelection(WaypointListScreen screen, Filled filled) {
		Waypoint selected = screen.selected;
		return selected != null && selected.getType() == Waypoint.Type.NORMAL
			&& filled.waypointId().equals(selected.getId()) && filled.context().isCurrent();
	}

	private static boolean fieldsReady(WaypointListScreen screen) {
		return screen.xField != null && screen.yField != null && screen.zField != null;
	}

	private static Texts typed(WaypointListScreen screen) {
		return new Texts(screen.xField.getValue(), screen.yField.getValue(), screen.zField.getValue());
	}

	private static void put(EditBox field, String text, int cursor) {
		if (text.equals(field.getValue())) return;
		field.setValue(text);
		field.setCursorPosition(cursor);
		field.setHighlightPos(cursor);
	}
}
