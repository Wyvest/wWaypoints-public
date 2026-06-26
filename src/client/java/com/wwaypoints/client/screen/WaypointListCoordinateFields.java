package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class WaypointListCoordinateFields {
	private WaypointListCoordinateFields() {
	}

	static boolean hasValidCoordinates(
		EditBox xField,
		EditBox yField,
		EditBox zField,
		boolean useHints,
		String createHintX,
		String createHintY,
		String createHintZ
	) {
		try {
			String xRaw = valueOrHint(xField, useHints ? createHintX : "");
			String yRaw = valueOrHint(yField, useHints ? createHintY : "");
			String zRaw = valueOrHint(zField, useHints ? createHintZ : "");
			if (xRaw.isBlank() || yRaw.isBlank() || zRaw.isBlank()) {
				return false;
			}
			Integer.parseInt(xRaw);
			Integer.parseInt(yRaw);
			Integer.parseInt(zRaw);
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	static BlockPos readPos(
		EditBox xField,
		EditBox yField,
		EditBox zField,
		boolean useHints,
		String createHintX,
		String createHintY,
		String createHintZ
	) {
		if (!hasValidCoordinates(xField, yField, zField, useHints, createHintX, createHintY, createHintZ)) {
			return null;
		}
		try {
			int x = Integer.parseInt(valueOrHint(xField, useHints ? createHintX : ""));
			int y = Integer.parseInt(valueOrHint(yField, useHints ? createHintY : ""));
			int z = Integer.parseInt(valueOrHint(zField, useHints ? createHintZ : ""));
			return new BlockPos(x, y, z);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	static void renderCenteredHint(GuiGraphics guiGraphics, Font font, EditBox field, String hint, int color) {
		if (guiGraphics == null || font == null || field == null || hint == null || hint.isBlank()) {
			return;
		}
		String v = field.getValue();
		if (v != null && !v.isBlank()) {
			return;
		}
		int innerX = field.getX() + (field.isBordered() ? 4 : 0);
		int innerW = field.getInnerWidth();
		int x = innerX + Math.max(0, (innerW - font.width(hint)) / 2);
		int y = field.isBordered() ? field.getY() + (field.getHeight() - 8) / 2 : field.getY();
		guiGraphics.drawString(font, Component.literal(hint), x, y, color, false);
	}

	static void renderCreateHints(
		GuiGraphics guiGraphics,
		Font font,
		boolean hasSelectedWaypoint,
		boolean createHintsActive,
		EditBox xField,
		EditBox yField,
		EditBox zField,
		String createHintX,
		String createHintY,
		String createHintZ,
		int color
	) {
		if (guiGraphics == null || font == null || hasSelectedWaypoint || !createHintsActive) {
			return;
		}
		if (xField == null || yField == null || zField == null || !xField.visible) {
			return;
		}
		renderCenteredHint(guiGraphics, font, xField, createHintX, color);
		renderCenteredHint(guiGraphics, font, yField, createHintY, color);
		renderCenteredHint(guiGraphics, font, zField, createHintZ, color);
	}

	static Hints clearHints(EditBox xField, EditBox yField, EditBox zField) {
		if (xField != null) xField.setSuggestion("");
		if (yField != null) yField.setSuggestion("");
		if (zField != null) zField.setSuggestion("");
		return new Hints(false, null, null, null);
	}

	static Hints hintsFor(BlockPos pos) {
		if (pos == null) {
			return new Hints(false, null, null, null);
		}
		return new Hints(true, Integer.toString(pos.getX()), Integer.toString(pos.getY()), Integer.toString(pos.getZ()));
	}

	static boolean isCoordinateFieldValue(String value) {
		if (value == null) {
			return false;
		}
		for (int i = 0; i < value.length(); i++) {
			if (!isCoordinateFieldCharacter(value.charAt(i))) {
				return false;
			}
		}
		return true;
	}

	static boolean isCoordinateFieldCharacter(int codepoint) {
		return codepoint == '-' || (codepoint >= '0' && codepoint <= '9');
	}

	static boolean focusedCoordinateFieldExists(WaypointListScreen screen) {
		return focusedCoordinateField(screen) != null;
	}

	static boolean focusNextCoordinateField(WaypointListScreen screen) {
		EditBox focused = focusedCoordinateField(screen);
		EditBox next = focused == screen.xField ? screen.yField : focused == screen.yField ? screen.zField : null;
		if (focused == null || next == null || !next.visible || !next.active) {
			return false;
		}
		focused.setFocused(false);
		screen.setFocused(next);
		next.setFocused(true);
		next.setCursorPosition(next.getValue().length());
		next.setHighlightPos(next.getCursorPosition());
		return true;
	}

	static boolean tryPasteIntoFocusedCoordinateField(WaypointListScreen screen) {
		EditBox focused = focusedCoordinateField(screen);
		if (focused == null) {
			return false;
		}
		String text;
		try {
			text = screen.minecraftClient() != null ? screen.minecraftClient().keyboardHandler.getClipboard() : "";
		} catch (Exception e) {
			screen.showStatusToast("Clipboard read failed.");
			return true;
		}
		CoordinateFieldPaste paste = parseCoordinateFieldPaste(screen, text, focused);
		if (paste == null) {
			screen.showStatusToast("Use only numbers, minus signs, and spaces.");
			return true;
		}
		applyCoordinateFieldPaste(screen, paste);
		return true;
	}

	private static String valueOrHint(EditBox field, String hint) {
		if (field == null) {
			return "";
		}
		String v = field.getValue();
		if (v != null && !v.isBlank()) {
			return v.trim();
		}
		if (hint != null && !hint.isBlank()) {
			return hint;
		}
		return "";
	}

	private static EditBox focusedCoordinateField(WaypointListScreen screen) {
		if (screen.xField != null && screen.xField.visible && screen.xField.isFocused()) {
			return screen.xField;
		}
		if (screen.yField != null && screen.yField.visible && screen.yField.isFocused()) {
			return screen.yField;
		}
		if (screen.zField != null && screen.zField.visible && screen.zField.isFocused()) {
			return screen.zField;
		}
		return null;
	}

	private static boolean isCoordinatePasteText(String value) {
		if (value == null) {
			return false;
		}
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c != ' ' && c != '-' && (c < '0' || c > '9')) {
				return false;
			}
		}
		return true;
	}

	private static CoordinateFieldPaste parseCoordinateFieldPaste(WaypointListScreen screen, String text, EditBox focused) {
		if (text == null || !isCoordinatePasteText(text)) {
			return null;
		}
		String trimmed = text.trim();
		if (trimmed.isEmpty()) {
			return null;
		}
		String[] parts = trimmed.split(" +");
		if (parts.length < 1 || parts.length > 3) {
			return null;
		}
		try {
			String first = Integer.toString(Integer.parseInt(parts[0]));
			if (parts.length == 1) {
				if (focused == screen.xField) return new CoordinateFieldPaste(first, null, null);
				if (focused == screen.yField) return new CoordinateFieldPaste(null, first, null);
				if (focused == screen.zField) return new CoordinateFieldPaste(null, null, first);
				return null;
			}
			String second = Integer.toString(Integer.parseInt(parts[1]));
			if (parts.length == 2) {
				if (focused == screen.xField) return new CoordinateFieldPaste(first, null, second);
				if (focused == screen.yField) return new CoordinateFieldPaste(null, first, second);
				return null;
			}
			String third = Integer.toString(Integer.parseInt(parts[2]));
			return new CoordinateFieldPaste(first, second, third);
		} catch (NumberFormatException ignored) {
			return null;
		}
	}

	private static void applyCoordinateFieldPaste(WaypointListScreen screen, CoordinateFieldPaste paste) {
		screen.suppressFieldUpdates = true;
		if (paste.x() != null && screen.xField != null) screen.xField.setValue(paste.x());
		if (paste.y() != null && screen.yField != null) screen.yField.setValue(paste.y());
		if (paste.z() != null && screen.zField != null) screen.zField.setValue(paste.z());
		screen.suppressFieldUpdates = false;
		screen.onCoordsChanged();
		screen.updateActionButtons();
	}

	record Hints(boolean active, String x, String y, String z) {
	}

	private record CoordinateFieldPaste(String x, String y, String z) {
	}
}







