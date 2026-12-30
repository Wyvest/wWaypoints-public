package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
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
		return ModPaths.configDir().resolve("wwaypoints_templates.json");
	}

	private static Path getLegacyPath() {
		return ModPaths.legacyConfigDir().resolve("wwaypoints_templates.json");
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
		Path path = getPath();
		AtomicJsonFile.keepBackupOfMissingFile(path);
		migrateLegacyIfNeeded();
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
					if (!WaypointTemplates.normalizeLoadedTemplate(t)) {
						continue;
					}
					out.add(t);
				}
			}
			return out;
		}
	}

	public static boolean save(List<WaypointTemplates.Template> templates) {
		JsonObject root = new JsonObject();
		root.addProperty("formatVersion", FORMAT_VERSION);
		root.add("templates", GSON.toJsonTree(templates != null ? templates : List.of()));
		return AtomicJsonFile.write(getPath(), GSON, root);
	}
}
