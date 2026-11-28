package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Pace the backend attaches to ordinary HTTP responses, for clients whose live
 * stream is down.
 *
 * The stream's ready and pace frames are the normal carrier. A client that cannot
 * hold the stream never hears them, so it would otherwise run at the idle defaults
 * exactly when the backend is busiest. The optional {@code X-WWaypoints-Pace}
 * header repeats the same fields, either as the stream's JSON pace object or as
 * {@code key=value} pairs separated by commas or semicolons. A missing, oversized
 * or malformed header changes nothing; unknown keys are ignored and every value is
 * clamped exactly as a stream frame would be.
 */
final class SharingHttpPace {
	static final String HEADER = "X-WWaypoints-Pace";
	private static final int MAX_HEADER_CHARS = 512;
	private static volatile JsonObject pending;

	private SharingHttpPace() {
	}

	/** Records a response's pace header, if it has a readable one. */
	static void observe(String header) {
		JsonObject parsed = parse(header);
		if (parsed != null) pending = parsed;
	}

	/** The latest unapplied HTTP pace merged over {@code current}, or null when none arrived. */
	static SharingStreamPace take(SharingStreamPace current) {
		JsonObject value = pending;
		if (value == null) return null;
		pending = null;
		return SharingStreamPace.parse(value, current);
	}

	/** Test seam; backend load is not account-scoped, so an account change keeps it. */
	static void reset() { pending = null; }

	static JsonObject parse(String header) {
		if (header == null) return null;
		String value = header.trim();
		if (value.isEmpty() || value.length() > MAX_HEADER_CHARS) return null;
		try {
			if (value.startsWith("{")) {
				var element = JsonParser.parseString(value);
				return element.isJsonObject() && element.getAsJsonObject().size() > 0 ? element.getAsJsonObject() : null;
			}
			JsonObject result = new JsonObject();
			for (String part : value.split("[,;]")) {
				int equals = part.indexOf('=');
				if (equals <= 0) continue;
				String key = part.substring(0, equals).trim().toLowerCase(java.util.Locale.ROOT);
				String number = part.substring(equals + 1).trim();
				if (!key.matches("[a-z_]{1,32}") || !number.matches("\\d{1,12}")) continue;
				result.addProperty(key, Long.parseLong(number));
			}
			return result.size() == 0 ? null : result;
		} catch (RuntimeException malformed) {
			return null;
		}
	}
}
