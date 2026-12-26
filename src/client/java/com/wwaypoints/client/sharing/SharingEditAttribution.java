package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Last-writer metadata carried only by synchronized payloads, never local waypoint files. */
public final class SharingEditAttribution {
	private static final String METADATA = "sharingEdit";
	private static final String EDITOR = "editor";
	private static final String ACTION = "action";
	private static final Pattern MINECRAFT_USERNAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
	private static final Set<String> ACTIONS = Set.of(
		"Created Waypoint", "Created Clump", "Created Group", "Created Folder",
		"Changed Name", "Changed Color", "Moved Waypoint", "Changed Visibility",
		"Changed Lock", "Changed Contents", "Changed Appearance", "Updated Waypoint"
	);
	private static final Map<String, Attribution> ATTRIBUTIONS = new HashMap<>();
	private static final Map<String, JsonObject> BASELINES = new HashMap<>();

	private SharingEditAttribution() { }

	public static synchronized Attribution get(String waypointId) {
		return waypointId != null ? ATTRIBUTIONS.get(waypointId) : null;
	}

	public static String localUsername() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft != null && minecraft.getUser() != null ? minecraft.getUser().getName() : "";
	}

	public static synchronized void decorate(JsonObject payload) {
		forEachItem(payload, item -> {
			String id = string(item, "id");
			Attribution attribution = ATTRIBUTIONS.get(id);
			if (attribution == null) return;
			JsonObject metadata = new JsonObject();
			metadata.addProperty(EDITOR, attribution.editor());
			metadata.addProperty(ACTION, attribution.action());
			item.add(METADATA, metadata);
		});
	}

	public static synchronized void accept(JsonObject payload) {
		forEachItem(payload, item -> {
			String id = string(item, "id");
			if (id.isBlank()) return;
			BASELINES.put(id, canonical(item));
			JsonObject metadata = object(item, METADATA);
			String editor = text(metadata, EDITOR);
			String action = text(metadata, ACTION);
			if (MINECRAFT_USERNAME.matcher(editor).matches() && ACTIONS.contains(action)) {
				ATTRIBUTIONS.put(id, new Attribution(editor, action));
			}
			else ATTRIBUTIONS.remove(id);
		});
	}

	public static synchronized void annotateLocalChanges(JsonObject payload, String editor) {
		String normalizedEditor = editor != null ? editor.trim() : "";
		if (normalizedEditor.isBlank()) normalizedEditor = "Unknown player";
		String finalEditor = normalizedEditor;
		forEachItem(payload, item -> {
			String id = string(item, "id");
			if (id.isBlank()) return;
			JsonObject current = canonical(item);
			JsonObject previous = BASELINES.get(id);
			if (previous == null || !SharingWireJson.equivalent(previous, current)) {
				ATTRIBUTIONS.put(id, new Attribution(finalEditor, action(previous, current)));
			}
			Attribution attribution = ATTRIBUTIONS.get(id);
			if (attribution != null) {
				JsonObject metadata = new JsonObject();
				metadata.addProperty(EDITOR, attribution.editor());
				metadata.addProperty(ACTION, attribution.action());
				item.add(METADATA, metadata);
			}
		});
		accept(payload);
	}

	public static synchronized void remove(Set<String> waypointIds) {
		if (waypointIds == null) return;
		waypointIds.forEach(id -> {
			ATTRIBUTIONS.remove(id);
			BASELINES.remove(id);
		});
	}

	private static String action(JsonObject previous, JsonObject current) {
		if (previous == null) return "Created " + typeName(string(current, "type"));
		if (changed(previous, current, "name")) return "Changed Name";
		if (changed(previous, current, "color")) return "Changed Color";
		if (changed(previous, current, "pos")) return "Moved Waypoint";
		JsonObject beforeDisplay = object(previous, "display");
		JsonObject afterDisplay = object(current, "display");
		if (changed(beforeDisplay, afterDisplay, "hidden")) return "Changed Visibility";
		if (changed(beforeDisplay, afterDisplay, "locked")) return "Changed Lock";
		if (changed(previous, current, "members") || changed(previous, current, "blocks")
			|| changed(previous, current, "open")) return "Changed Contents";
		if (changed(previous, current, "icon") || changed(previous, current, "label")
			|| changed(previous, current, "properties") || changed(previous, current, "display")
			|| changed(previous, current, "blockModelShape")) return "Changed Appearance";
		return "Updated Waypoint";
	}

	private static String typeName(String type) {
		return switch (type) {
			case "clump" -> "Clump";
			case "group" -> "Group";
			case "folder" -> "Folder";
			default -> "Waypoint";
		};
	}

	private static boolean changed(JsonObject before, JsonObject after, String key) {
		JsonElement left = before != null ? before.get(key) : null;
		JsonElement right = after != null ? after.get(key) : null;
		return !SharingWireJson.equivalent(left, right);
	}

	private static JsonObject canonical(JsonObject item) {
		// Compare wire values: Gson otherwise compares local floats at widened double
		// precision against parsed decimals, falsely treating untouched items as edits.
		JsonObject copy = SharingWireJson.copy(item);
		copy.remove(METADATA);
		return copy;
	}

	private static JsonObject object(JsonObject parent, String key) {
		return parent != null && parent.has(key) && parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : null;
	}

	private static String string(JsonObject parent, String key) {
		return parent != null && parent.has(key) && parent.get(key).isJsonPrimitive() ? parent.get(key).getAsString() : "";
	}

	private static String text(JsonObject parent, String key) {
		return parent != null && parent.has(key) && parent.get(key).isJsonPrimitive()
			&& parent.getAsJsonPrimitive(key).isString() ? parent.get(key).getAsString() : "";
	}

	private static void forEachItem(JsonObject payload, java.util.function.Consumer<JsonObject> consumer) {
		JsonArray items = payload != null && payload.has("items") && payload.get("items").isJsonArray()
			? payload.getAsJsonArray("items") : null;
		if (items == null) return;
		for (JsonElement element : items) if (element.isJsonObject()) consumer.accept(element.getAsJsonObject());
	}

	public record Attribution(String editor, String action) { }
}
