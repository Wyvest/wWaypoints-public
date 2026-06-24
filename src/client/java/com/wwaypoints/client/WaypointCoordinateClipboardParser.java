package com.wwaypoints.client;

import net.minecraft.core.BlockPos;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WaypointCoordinateClipboardParser {
	private static final Pattern COORDINATE_TRIPLE = Pattern.compile(
		"([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)"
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
			return null;
		}
		try {
			BlockPos position = new BlockPos(
				Integer.parseInt(matcher.group(1)),
				Integer.parseInt(matcher.group(2)),
				Integer.parseInt(matcher.group(3))
			);
			return new Parsed(position, sanitizeNamePrefix(raw.substring(0, matcher.start())));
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

	public record Parsed(BlockPos position, String namePrefix) {
	}
}
