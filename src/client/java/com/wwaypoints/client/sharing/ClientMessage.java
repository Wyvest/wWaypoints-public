package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * One message waiting for this account.
 *
 * An update message deliberately carries no title or body. Its wording lives in
 * the client so it stays translatable and so the server cannot use this channel
 * to put arbitrary text in front of a player.
 */
public record ClientMessage(String id, Kind kind, String title, String body) {
	public enum Kind { NORMAL, UPDATE }

	/** Matches the column widths the backend validates against. */
	private static final int MAX_TITLE = 120;
	private static final int MAX_BODY = 1000;
	/** A client shows one popup at a time; a longer backlog is not worth holding. */
	private static final int MAX_MESSAGES = 5;

	public boolean valid() {
		if (id.length() != 32 || !id.matches("[0-9a-f]{32}")) return false;
		return kind == Kind.UPDATE || (!title.isBlank() && !body.isBlank());
	}

	/** Decode one message pushed down the event stream. */
	static ClientMessage fromSignal(JsonObject event) {
		ClientMessage message = parseOne(event);
		return message != null && message.valid() ? message : null;
	}

	static List<ClientMessage> parse(JsonObject payload) {
		List<ClientMessage> result = new ArrayList<>();
		JsonElement raw = payload == null ? null : payload.get("announcements");
		if (raw == null || !raw.isJsonArray()) return List.of();
		JsonArray values = raw.getAsJsonArray();
		for (JsonElement value : values) {
			if (result.size() >= MAX_MESSAGES) break;
			if (!value.isJsonObject()) continue;
			ClientMessage message = parseOne(value.getAsJsonObject());
			// A malformed entry is skipped rather than failing the whole read: a
			// broken message must not also cost the player their entitlement check.
			if (message != null && message.valid()) result.add(message);
		}
		return List.copyOf(result);
	}

	private static ClientMessage parseOne(JsonObject value) {
		String id = string(value, "id", 32);
		Kind kind = switch (string(value, "kind", 16)) {
			case "update" -> Kind.UPDATE;
			case "normal" -> Kind.NORMAL;
			default -> null;
		};
		if (kind == null || id.isEmpty()) return null;
		if (kind == Kind.UPDATE) return new ClientMessage(id, kind, "", "");
		return new ClientMessage(id, kind, string(value, "title", MAX_TITLE), string(value, "body", MAX_BODY));
	}

	private static String string(JsonObject value, String field, int limit) {
		JsonElement element = value.get(field);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) return "";
		String text = element.getAsString();
		return text.length() > limit ? text.substring(0, limit) : text;
	}
}
