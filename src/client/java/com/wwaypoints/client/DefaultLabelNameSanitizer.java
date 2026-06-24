package com.wwaypoints.client;

public final class DefaultLabelNameSanitizer {
	private static final int MAX_STORED_LENGTH = 128;

	private DefaultLabelNameSanitizer() {
	}

	public static String sanitizeInput(String raw) {
		return sanitize(raw, false);
	}

	public static String sanitizeStored(String raw) {
		return sanitize(raw, true);
	}

	private static String sanitize(String raw, boolean clampLength) {
		if (raw == null) {
			return "";
		}
		String s = raw.trim();
		if (clampLength && s.length() > MAX_STORED_LENGTH) {
			s = s.substring(0, MAX_STORED_LENGTH);
		}
		if (s.equalsIgnoreCase("<default name>") || s.equalsIgnoreCase("<default empty>")) {
			return "";
		}
		return s;
	}
}
