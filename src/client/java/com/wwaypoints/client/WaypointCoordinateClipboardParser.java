package com.wwaypoints.client;

import net.minecraft.core.BlockPos;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WaypointCoordinateClipboardParser {
	private static final Pattern COORDINATE_TRIPLE = Pattern.compile(
		"([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)"
	);
	// Copy Coords can write small offsets as "~2.5E-4". Only whole numbers count, so "120 ~ 14.5" is not a match.
	private static final Pattern DYNAMIC_Y_TRIPLE = Pattern.compile(
		"(?<![\\w.~+-])([+-]?\\d+)\\s*[ ,/|;]+\\s*(~(?:[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?)?)"
			+ "\\s*[ ,/|;]+\\s*([+-]?\\d+)(?![\\w.~+-])"
	);

	private WaypointCoordinateClipboardParser() {
	}

	public static Parsed parse(String clipboardText) {
		if (clipboardText == null) {
			return null;
		}
		String raw = clipboardText.trim();
		if (raw.isEmpty() || raw.charAt(0) == '{' || raw.charAt(0) == '[') {
			return null;
		}
		Matcher matcher = COORDINATE_TRIPLE.matcher(raw);
		if (!matcher.find()) {
			// Fixed coordinates anywhere in the text win over a dynamic height.
			matcher = DYNAMIC_Y_TRIPLE.matcher(raw);
			if (!matcher.find()) {
				return null;
			}
		}
		try {
			Double dynamicYOffset = parseDynamicYOffset(matcher.group(2));
			BlockPos position = new BlockPos(
				Integer.parseInt(matcher.group(1)),
				dynamicYOffset != null ? 0 : Integer.parseInt(matcher.group(2)),
				Integer.parseInt(matcher.group(3))
			);
			return new Parsed(position, sanitizeNamePrefix(raw.substring(0, matcher.start())), dynamicYOffset);
		} catch (NumberFormatException ignored) {
			return null;
		}
	}

	/** The offset in "~", "~2" or "~-1.5", or null when the text is not a height that follows the player. */
	public static Double parseDynamicYOffset(String value) {
		if (value == null) {
			return null;
		}
		String raw = value.trim();
		if (!raw.startsWith("~")) {
			return null;
		}
		String offset = raw.substring(1).trim();
		if (offset.isEmpty()) {
			return 0.0;
		}
		try {
			double parsed = Double.parseDouble(offset);
			return Double.isFinite(parsed) ? parsed : null;
		} catch (NumberFormatException ignored) {
			return null;
		}
	}

	static String sanitizeNamePrefix(String prefix) {
		if (prefix == null) {
			return "";
		}
		String value = prefix.trim();
		while (!value.isEmpty()) {
			char last = value.charAt(value.length() - 1);
			if (last != '(' && last != '[' && last != '{' && last != ':' && last != ','
				&& last != '-' && last != '–' && last != '—') {
				break;
			}
			value = value.substring(0, value.length() - 1).trim();
		}
		return value;
	}

	/** With a dynamic Y offset, the position's own Y is only a placeholder. */
	public record Parsed(BlockPos position, String namePrefix, Double dynamicYOffset) {
		public boolean dynamicY() {
			return dynamicYOffset != null;
		}

		/** The position to store, keeping the given height while Y follows the player. */
		public BlockPos positionAt(int currentY) {
			return dynamicY() ? new BlockPos(position.getX(), currentY, position.getZ()) : position;
		}
	}
}
