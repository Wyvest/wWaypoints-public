package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointCoordinateClipboardParser;
import com.wwaypoints.client.compat.WidgetVisibility;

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
			if (isDynamicYValue(yRaw)) {
				parseDynamicYOffset(yRaw);
				if (useHints && (createHintY == null || createHintY.isBlank())) {
					return false;
				}
			} else {
				Integer.parseInt(yRaw);
			}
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
		return readPos(xField, yField, zField, useHints, createHintX, createHintY, createHintZ, null);
	}

	static BlockPos readPos(
		EditBox xField,
		EditBox yField,
		EditBox zField,
		boolean useHints,
		String createHintX,
		String createHintY,
		String createHintZ,
		Integer dynamicYFallback
	) {
		if (!hasValidCoordinates(xField, yField, zField, useHints, createHintX, createHintY, createHintZ)) {
			return null;
		}
		try {
			int x = Integer.parseInt(valueOrHint(xField, useHints ? createHintX : ""));
			String yRaw = valueOrHint(yField, useHints ? createHintY : "");
			int y = isDynamicYValue(yRaw)
				? dynamicYOrHintY(dynamicYFallback, useHints ? createHintY : "")
				: Integer.parseInt(yRaw);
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
		int innerX = field.getX() + (CompatEditBox.isBordered(field) ? 4 : 0);
		int innerW = field.getInnerWidth();
		int x = innerX + Math.max(0, (innerW - font.width(hint)) / 2);
		int y = CompatEditBox.isBordered(field) ? field.getY() + (field.getHeight() - 8) / 2 : field.getY();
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
		if (xField == null || yField == null || zField == null || !WidgetVisibility.get(xField)) {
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

	static boolean isAllowedFocusedCoordinateFieldCharacter(WaypointListScreen screen, int codepoint) {
		if (isCoordinateFieldCharacter(codepoint)) {
			return true;
		}
		return (codepoint == '~' || codepoint == '+' || codepoint == '.') && focusedCoordinateField(screen) == screen.yField;
	}

	static boolean isYCoordinateFieldValue(String value) {
		return isCoordinateFieldValue(value) || isDynamicYInputValue(value);
	}

	static boolean isDynamicYValue(EditBox field) {
		return field != null && isDynamicYValue(field.getValue());
	}

	static boolean isDynamicYValue(String value) {
		return parseDynamicYOffset(value) != null;
	}

	static double dynamicYOffset(EditBox field) {
		Double offset = field != null ? parseDynamicYOffset(field.getValue()) : null;
		return offset != null ? offset : 0.0;
	}

	static String formatDynamicYValue(double offset) {
		if (!Double.isFinite(offset) || Math.abs(offset) < 0.0000001) {
			return "~";
		}
		if (Math.rint(offset) == offset && offset >= Integer.MIN_VALUE && offset <= Integer.MAX_VALUE) {
			return "~" + Long.toString(Math.round(offset));
		}
		String text = Double.toString(offset);
		if (text.endsWith(".0")) {
			text = text.substring(0, text.length() - 2);
		}
		return "~" + text;
	}

	static boolean focusedCoordinateFieldExists(WaypointListScreen screen) {
		return focusedCoordinateField(screen) != null;
	}

	static boolean setFocusedYFieldDynamic(WaypointListScreen screen) {
		EditBox focused = focusedCoordinateField(screen);
		if (focused != screen.yField || !WidgetVisibility.get(focused) || !focused.active) {
			return false;
		}
		focused.setValue("~");
		focused.setCursorPosition(focused.getValue().length());
		focused.setHighlightPos(focused.getCursorPosition());
		return true;
	}

	static boolean focusNextCoordinateField(WaypointListScreen screen) {
		EditBox focused = focusedCoordinateField(screen);
		EditBox next = focused == screen.xField ? screen.yField : focused == screen.yField ? screen.zField : null;
		if (focused == null || next == null || !WidgetVisibility.get(next) || !next.active) {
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

	/** The height to store while Y follows the player, or null to use the draft's hint. */
	static Integer dynamicYFallback(Waypoint selected, boolean hintsActive, BlockPos standing) {
		if (selected != null) return selected.getY();
		return hintsActive || standing == null ? null : standing.getY();
	}

	private static int dynamicYOrHintY(Integer dynamicYFallback, String hint) {
		if (dynamicYFallback != null) {
			return dynamicYFallback;
		}
		if (hint != null && !hint.isBlank()) {
			return Integer.parseInt(hint.trim());
		}
		throw new NumberFormatException("Missing dynamic Y fallback");
	}

	private static EditBox focusedCoordinateField(WaypointListScreen screen) {
		if (screen.xField != null && WidgetVisibility.get(screen.xField) && screen.xField.isFocused()) {
			return screen.xField;
		}
		if (screen.yField != null && WidgetVisibility.get(screen.yField) && screen.yField.isFocused()) {
			return screen.yField;
		}
		if (screen.zField != null && WidgetVisibility.get(screen.zField) && screen.zField.isFocused()) {
			return screen.zField;
		}
		return null;
	}

	static boolean isCoordinatePasteText(String value) {
		if (value == null) {
			return false;
		}
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			// Copy Coords writes a very small or large dynamic height with an exponent, such as "~2.5E-4".
			if (c != ' ' && c != '-' && c != '+' && c != '.' && c != '~' && c != 'e' && c != 'E' && (c < '0' || c > '9')) {
				return false;
			}
		}
		return true;
	}

	/** Three complete coordinates in one field can only come from a paste, because the fields never hold a space. */
	static boolean isCoordinateTriple(String value) {
		if (!isCoordinatePasteText(value)) {
			return false;
		}
		String[] parts = value.trim().split(" +");
		if (parts.length != 3) {
			return false;
		}
		try {
			parseIntPart(parts[0]);
			parseYPart(parts[1]);
			parseIntPart(parts[2]);
			return true;
		} catch (NumberFormatException ignored) {
			return false;
		}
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
			if (parts.length == 1) {
				String first = focused == screen.yField ? parseYPart(parts[0]) : parseIntPart(parts[0]);
				if (focused == screen.xField) return new CoordinateFieldPaste(first, null, null);
				if (focused == screen.yField) return new CoordinateFieldPaste(null, first, null);
				if (focused == screen.zField) return new CoordinateFieldPaste(null, null, first);
				return null;
			}
			if (parts.length == 2) {
				if (focused == screen.xField) return new CoordinateFieldPaste(parseIntPart(parts[0]), null, parseIntPart(parts[1]));
				if (focused == screen.yField) return new CoordinateFieldPaste(null, parseYPart(parts[0]), parseIntPart(parts[1]));
				return null;
			}
			return new CoordinateFieldPaste(parseIntPart(parts[0]), parseYPart(parts[1]), parseIntPart(parts[2]));
		} catch (NumberFormatException ignored) {
			return null;
		}
	}

	private static String parseIntPart(String raw) {
		return Integer.toString(Integer.parseInt(raw));
	}

	private static String parseYPart(String raw) {
		Double offset = parseDynamicYOffset(raw);
		return offset != null ? formatDynamicYValue(offset) : Integer.toString(Integer.parseInt(raw));
	}

	private static boolean isDynamicYInputValue(String value) {
		if (value == null) {
			return false;
		}
		String raw = value.trim();
		if (!raw.startsWith("~")) {
			return false;
		}
		String offset = raw.substring(1);
		if (offset.isEmpty() || offset.equals("-") || offset.equals("+") || offset.equals(".") || offset.equals("-.") || offset.equals("+.")) {
			return true;
		}
		return parseDynamicYOffset(raw) != null || offset.matches("[+-]?[0-9]*\\.?[0-9]*");
	}

	private static Double parseDynamicYOffset(String value) {
		return WaypointCoordinateClipboardParser.parseDynamicYOffset(value);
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







