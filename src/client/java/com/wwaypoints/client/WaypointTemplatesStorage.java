package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class WaypointTemplatesStorage {
	private static final int FORMAT_VERSION = 1;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private WaypointTemplatesStorage() {
	}

	private static Path getPath() {
		return WwPaths.configDir().resolve("wwaypoints_templates.json");
	}

	private static Path getLegacyPath() {
		return WwPaths.legacyConfigDir().resolve("wwaypoints_templates.json");
	}

	private static void migrateLegacyIfNeeded() {
		Path legacy = getLegacyPath();
		Path current = getPath();
		if (!Files.exists(current) && Files.exists(legacy)) {
			try {
				Files.createDirectories(current.getParent());
			} catch (IOException ignored) {
			}
			try {
				Files.copy(legacy, current, StandardCopyOption.COPY_ATTRIBUTES);
			} catch (IOException ignored) {
			}
			Path legacyBak = legacy.resolveSibling(legacy.getFileName().toString() + ".bak");
			Path currentBak = current.resolveSibling(current.getFileName().toString() + ".bak");
			if (Files.exists(legacyBak) && !Files.exists(currentBak)) {
				try {
					Files.copy(legacyBak, currentBak, StandardCopyOption.COPY_ATTRIBUTES);
				} catch (IOException ignored) {
				}
			}
		}
	}

	public static List<WaypointTemplates.Template> load() {
		migrateLegacyIfNeeded();
		Path path = getPath();
		if (!Files.exists(path)) {
			return List.of();
		}
		try {
			return loadFromPath(path);
		} catch (Exception e) {
			Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
			if (Files.exists(bak)) {
				try {
					return loadFromPath(bak);
				} catch (Exception ignored) {
				}
			}
			return List.of();
		}
	}

	private static List<WaypointTemplates.Template> loadFromPath(Path path) throws IOException {
		try (BufferedReader reader = Files.newBufferedReader(path)) {
			JsonElement root = GSON.fromJson(reader, JsonElement.class);
			if (root == null || !root.isJsonObject()) {
				return List.of();
			}
			JsonObject obj = root.getAsJsonObject();
			int ver = obj.has("formatVersion") ? obj.get("formatVersion").getAsInt() : FORMAT_VERSION;
			if (ver != FORMAT_VERSION) {
				return List.of();
			}
			if (!obj.has("templates")) {
				return List.of();
			}
			WaypointTemplates.Template[] arr = GSON.fromJson(obj.get("templates"), WaypointTemplates.Template[].class);
			List<WaypointTemplates.Template> out = new ArrayList<>();
			if (arr != null) {
				for (WaypointTemplates.Template t : arr) {
					if (t == null || t.name == null || t.name.isBlank()) {
						continue;
					}
					if (t.anchor == null) {
						t.anchor = new WaypointTemplates.Anchor();
						t.anchor.facing = WaypointTemplates.Facing.NORTH;
					}
					if (t.group == null) {
						t.group = new WaypointTemplates.Group();
						t.group.colorRgb = 0xAAAAAA;
					}
					if (t.members == null) {
						t.members = List.of();
					}
					if (t.group.displayMode == null) {
						Waypoint.LabelType lt = t.group.labelType != null ? t.group.labelType : Waypoint.LabelType.INITIAL;
						t.group.displayMode = lt == Waypoint.LabelType.NONE ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
					}
					for (WaypointTemplates.Member m : t.members) {
						if (m == null) continue;
						if (m.displayMode == null) {
							Waypoint.LabelType lt = m.labelType != null ? m.labelType : Waypoint.LabelType.INITIAL;
							m.displayMode = lt == Waypoint.LabelType.NONE ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
						}
					}
					out.add(t);
				}
			}
			return out;
		}
	}

	public static void save(List<WaypointTemplates.Template> templates) {
		Path path = getPath();
		try {
			Files.createDirectories(path.getParent());
		} catch (IOException ignored) {
		}
		JsonObject root = new JsonObject();
		root.addProperty("formatVersion", FORMAT_VERSION);
		root.add("templates", GSON.toJsonTree(templates != null ? templates : List.of()));

		Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
		Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
		try (BufferedWriter writer = Files.newBufferedWriter(tmp)) {
			GSON.toJson(root, writer);
		} catch (IOException ignored) {
			return;
		}
		try {
			if (Files.exists(path)) {
				Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
			}
		} catch (IOException ignored) {
		}
		try {
			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException ignored) {
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored2) {
			}
		}
	}
}
