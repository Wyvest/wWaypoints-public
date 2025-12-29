package com.wwaypoints.importers.xaero;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import java.util.ArrayList;
import java.util.List;

final class XaeroWaypointParser {
	private XaeroWaypointParser() {}

	record Parsed(String name, int x, int y, int z, Integer rgb) {}

	private static final Pattern MINIMAP_WAYPOINT = Pattern.compile(
		"(?i)^\\s*waypoint\\s*:\\s*(.*?)\\s*:\\s*[A-Z]\\s*:\\s*([+-]?\\d+)\\s*:\\s*([+-]?\\d+)\\s*:\\s*([+-]?\\d+)\\s*:"
	);

	static Parsed parseLine(String line) {
		if (line == null) return null;
		String raw = line.trim();
		if (raw.isEmpty()) return null;
		if (raw.startsWith("#") || raw.startsWith("//")) return null;

		// Xaero minimap format:
		// waypoint: <name> :A: <x> :<y>:<z>: ... (ignore trailing fields)
		Matcher m = MINIMAP_WAYPOINT.matcher(raw);
		if (m.find()) {
			String name = safeName(m.group(1));
			if (name.isEmpty()) return null;
			Integer x = tryParseInt(m.group(2));
			Integer y = tryParseInt(m.group(3));
			Integer z = tryParseInt(m.group(4));
			if (x == null || y == null || z == null) return null;
			return new Parsed(name, x, y, z, null);
		}

		// Xaero format is colon-delimited; we best-effort parse without assuming a specific schema.
		String[] parts = raw.split(":");
		if (parts.length < 4) {
			return null;
		}
		String name = safeName(parts[0]);
		if (name.isEmpty()) {
			return null;
		}

		List<Integer> ints = new ArrayList<>(4);
		for (int i = 1; i < parts.length; i++) {
			Integer v = tryParseInt(parts[i]);
			if (v != null) {
				ints.add(v);
				if (ints.size() >= 4) break;
			}
		}
		if (ints.size() < 3) {
			return null;
		}
		int x = ints.get(0);
		int y = ints.get(1);
		int z = ints.get(2);

		Integer rgb = null;
		// First extra int after XYZ is often a color.
		if (ints.size() >= 4) {
			rgb = normalizeColor(ints.get(3));
		} else if (parts.length >= 5) {
			// Sometimes color appears as hex string.
			rgb = tryParseColor(parts[4]);
		}

		return new Parsed(name, x, y, z, rgb);
	}

	private static String safeName(String s) {
		if (s == null) return "";
		return s.trim();
	}

	private static Integer tryParseInt(String s) {
		if (s == null) return null;
		String t = s.trim();
		if (t.isEmpty()) return null;
		// allow leading +/-
		if (!t.matches("[+-]?\\d+")) return null;
		try {
			return Integer.parseInt(t);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Integer tryParseColor(String s) {
		if (s == null) return null;
		String t = s.trim();
		if (t.isEmpty()) return null;
		try {
			if (t.startsWith("#")) {
				return normalizeColor((int) Long.parseLong(t.substring(1), 16));
			}
			if (t.startsWith("0x") || t.startsWith("0X")) {
				return normalizeColor((int) Long.parseLong(t.substring(2), 16));
			}
			// some formats store as decimal int
			if (t.matches("[+-]?\\d+")) {
				return normalizeColor(Integer.parseInt(t));
			}
		} catch (NumberFormatException ignored) {
		}
		return null;
	}

	private static Integer normalizeColor(int v) {
		// Xaero sometimes stores ARGB; we only keep RGB.
		return v & 0xFFFFFF;
	}
}
