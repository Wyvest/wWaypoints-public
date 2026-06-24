package com.wwaypoints.client.screen;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.wwaypoints.client.ColorUtil;

final class HexColorText {
	private static final Pattern RGB_FUNCTION = Pattern.compile("(?i)rgba?\\s*\\(\\s*(\\d{1,3})\\s*[, ]\\s*(\\d{1,3})\\s*[, ]\\s*(\\d{1,3})");
	private static final Pattern HEX_TOKEN = Pattern.compile("(?i)(?:#|0x)?([0-9a-f]{8}|[0-9a-f]{6}|[0-9a-f]{3})");

	private HexColorText() {
	}

	static boolean isValidEdit(String text) {
		return true;
	}

	static Integer parseFlexible(String text) {
		if (text == null) {
			return null;
		}
		String s = text.trim();
		if (s.isEmpty()) {
			return null;
		}
		Matcher rgb = RGB_FUNCTION.matcher(s);
		if (rgb.find()) {
			int r = clamp255(parseInt(rgb.group(1), 0));
			int g = clamp255(parseInt(rgb.group(2), 0));
			int b = clamp255(parseInt(rgb.group(3), 0));
			return (r << 16) | (g << 8) | b;
		}
		Matcher hex = HEX_TOKEN.matcher(s);
		if (hex.find()) {
			String token = hex.group(1);
			if (token.length() == 3) {
				int r = Character.digit(token.charAt(0), 16);
				int g = Character.digit(token.charAt(1), 16);
				int b = Character.digit(token.charAt(2), 16);
				return ((r * 17) << 16) | ((g * 17) << 8) | (b * 17);
			}
			try {
				int parsed = (int) Long.parseLong(token, 16);
				return parsed & 0xFFFFFF;
			} catch (Exception ignored) {
			}
		}
		return null;
	}

	static boolean looksLikeIncompleteHex(String text) {
		if (text == null) {
			return false;
		}
		String s = text.trim();
		if (s.startsWith("#")) s = s.substring(1);
		if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
		if (s.isEmpty() || s.length() >= 3) {
			return false;
		}
		for (int i = 0; i < s.length(); i++) {
			if (Character.digit(s.charAt(i), 16) < 0) {
				return false;
			}
		}
		return true;
	}

	static String format(int rgb) {
		return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
	}

	private static int parseInt(String raw, int fallback) {
		try {
			return Integer.parseInt(raw);
		} catch (Exception ignored) {
			return fallback;
		}
	}

	private static int clamp255(int value) {
		return ColorUtil.clampChannel(value);
	}
}
