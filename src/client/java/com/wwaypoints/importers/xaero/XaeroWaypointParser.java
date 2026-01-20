package com.wwaypoints.importers.xaero;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import java.util.ArrayList;
import java.util.List;

final class XaeroWaypointParser {
	private XaeroWaypointParser() {}

	record Parsed(String name, int x, int y, int z, Integer rgb, boolean disabled) {}

	// Best-effort mapping for Xaero's 0..15 color index (commonly matches Minecraft formatting colors).
	private static final int[] COLOR_INDEX_RGB = new int[] {
		0x000000, // 0 black
		0x0000AA, // 1 dark blue
		0x00AA00, // 2 dark green
		0x00AAAA, // 3 dark aqua
		0xAA0000, // 4 dark red
		0xAA00AA, // 5 dark purple
		0xFFAA00, // 6 gold
		0xAAAAAA, // 7 gray
		0x555555, // 8 dark gray
		0x5555FF, // 9 blue
		0x55FF55, // 10 green
		0x55FFFF, // 11 aqua
		0xFF5555, // 12 red
		0xFF55FF, // 13 light purple
		0xFFFF55, // 14 yellow
		0xFFFFFF  // 15 white
	};

	private static final Pattern MINIMAP_WAYPOINT = Pattern.compile(
		"(?i)^\\s*waypoint\\s*:\\s*(.*?)\\s*:\\s*([^:]*)\\s*:\\s*([+-]?\\d+)\\s*:\\s*([+-]?\\d+)\\s*:\\s*([+-]?\\d+)\\s*:"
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
			Integer x = tryParseInt(m.group(3));
			Integer y = tryParseInt(m.group(4));
			Integer z = tryParseInt(m.group(5));
			if (x == null || y == null || z == null) return null;

			Integer rgb = null;
			boolean disabled = false;
			// Xaero typically stores a color/index right after Z.
			int afterZ = m.end();
			String tail = null;
			if (afterZ >= 0 && afterZ <= raw.length()) {
				tail = raw.substring(afterZ);
				String[] tokens = tail.split(":", -1);
				if (tokens.length >= 1) {
					rgb = parseMinimapColorToken(tokens[0]);
				}
				// Format: ...:<color>:<disabled>:...
				if (tokens.length >= 2) {
					Boolean d = parseBoolToken(tokens[1]);
					if (d != null) disabled = d;
				}
			}
			// Fallback: scan any remaining tokens for a likely hex/ARGB value.
			if (rgb == null && tail != null && !tail.isBlank()) {
				String[] parts = tail.split(":");
				for (String part : parts) {
					Integer c = parseMinimapColorToken(part);
					if (c != null && (looksLikeHex(part) || (c & 0xFFFFFF) >= 0x010000)) {
						rgb = c;
						break;
					}
				}
			}
			return new Parsed(name, x, y, z, rgb, disabled);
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

		return new Parsed(name, x, y, z, rgb, false);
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

	private static boolean looksLikeHex(String token) {
		if (token == null) return false;
		String t = token.trim();
		if (t.isEmpty()) return false;
		if (t.startsWith("#") || t.startsWith("0x") || t.startsWith("0X")) return true;
		return t.matches("(?i)^[0-9a-f]{6,8}$");
	}

	private static Integer parseMinimapColorToken(String token) {
		if (token == null) return null;
		String t = token.trim();
		if (t.isEmpty()) return null;
		if (looksLikeHex(t)) {
			return tryParseColor(t);
		}
		// Most minimap waypoint lines store a 0..15 palette index.
		Integer v = tryParseInt(t);
		if (v == null) return null;
		if (v >= 0 && v < COLOR_INDEX_RGB.length) {
			return COLOR_INDEX_RGB[v];
		}
		return normalizeColor(v);
	}

	private static Boolean parseBoolToken(String token) {
		if (token == null) return null;
		String t = token.trim().toLowerCase(Locale.ROOT);
		if (t.isEmpty()) return null;
		if ("true".equals(t)) return Boolean.TRUE;
		if ("false".equals(t)) return Boolean.FALSE;
		if ("1".equals(t)) return Boolean.TRUE;
		if ("0".equals(t)) return Boolean.FALSE;
		return null;
	}
}
