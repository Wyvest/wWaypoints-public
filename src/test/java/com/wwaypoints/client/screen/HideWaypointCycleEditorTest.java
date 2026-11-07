package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HideWaypointCycleEditorTest {
	@Test
	void disablingCancelsPendingEditsAndDragWithoutChangingSavedOptions() throws Exception {
		ModConfig config = new ModConfig();
		config.hideWaypointCycleThresholds = new int[]{-1, 100, 0};
		HideWaypointCycleEditor editor = new HideWaypointCycleEditor(0, 0, 400, 58, config);
		int[] saved = config.hideWaypointCycleThresholds.clone();
		set(editor, "editingIndex", 1);
		set(editor, "editingText", "250");
		set(editor, "draggingIndex", 1);
		set(editor, "dragMoved", true);
		set(editor, "deleteMenuOpen", true);

		editor.active = false;
		editor.setFocused(false);

		assertArrayEquals(saved, config.hideWaypointCycleThresholds);
		assertEquals(-1, get(editor, "editingIndex"));
		assertEquals(-1, get(editor, "draggingIndex"));
		assertEquals(false, get(editor, "deleteMenuOpen"));
		assertFalse(editor.isFocused());
		assertFalse(editor.mouseClicked(null, false));
		assertFalse(editor.mouseDragged(null, 10, 0));
		assertFalse(editor.mouseReleased(null));
		assertFalse(editor.keyPressed(null));
	}

	private static void set(HideWaypointCycleEditor editor, String name, Object value) throws Exception {
		Field field = HideWaypointCycleEditor.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(editor, value);
	}

	private static Object get(HideWaypointCycleEditor editor, String name) throws Exception {
		Field field = HideWaypointCycleEditor.class.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(editor);
	}
}
