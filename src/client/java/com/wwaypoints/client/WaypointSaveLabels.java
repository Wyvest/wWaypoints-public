package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Display names never rename Minecraft saves or change waypoint lookup keys. */
public final class WaypointSaveLabels {
	public static final int MAX_LABEL_LENGTH = 128;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private WaypointSaveLabels() { }

	public static synchronized String title(Path source, String fallback) {
		try {
			JsonObject labels = read();
			var value = labels.get(key(source));
			return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
				&& valid(value.getAsString()) ? value.getAsString() : fallback;
		} catch (IOException | RuntimeException ignored) {
			return fallback;
		}
	}

	public static synchronized void rename(Path source, String label) throws IOException {
		String trimmed = label == null ? "" : label.trim();
		if (!valid(trimmed)) throw new IOException("Use a name between 1 and " + MAX_LABEL_LENGTH + " characters.");
		for (String suffix : new String[] {"", ".bak", ".tmp"}) checkNoLinks(path().resolveSibling(path().getFileName() + suffix));
		JsonObject labels = read();
		// Restore a recovered primary before the writer rotates it over the good backup.
		try { read(path()); }
		catch (IOException invalid) {
			Path backup = path().resolveSibling(path().getFileName() + ".bak");
			if (Files.exists(backup)) Files.copy(backup, path(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		}
		labels.addProperty(key(source), trimmed);
		if (!AtomicJsonFile.write(path(), GSON, labels)) throw new IOException("Could not save the display name.");
	}

	private static boolean valid(String label) {
		return !label.isBlank() && label.length() <= MAX_LABEL_LENGTH && label.chars().noneMatch(Character::isISOControl);
	}

	private static String key(Path source) throws IOException {
		Path root = ModPaths.baseDir().toAbsolutePath().normalize();
		Path normalized = source.toAbsolutePath().normalize();
		if (!normalized.startsWith(root) || normalized.equals(root)) throw new IOException("Invalid save location.");
		return root.relativize(normalized).toString().replace('\\', '/');
	}

	private static Path path() { return ModPaths.configDir().resolve("world-save-labels.json"); }

	private static JsonObject read() throws IOException {
		Path primary = path();
		Path backup = primary.resolveSibling(primary.getFileName() + ".bak");
		if (!Files.exists(primary) && !Files.exists(backup)) return new JsonObject();
		try { return read(primary); }
		catch (IOException failure) { return read(backup); }
	}

	private static JsonObject read(Path path) throws IOException {
		checkNoLinks(path);
		try (var reader = Files.newBufferedReader(path)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		} catch (RuntimeException error) {
			throw new IOException("Could not read saved world names.", error);
		}
	}

	private static void checkNoLinks(Path path) throws IOException {
		for (Path current = path.toAbsolutePath(); current != null; current = current.getParent()) {
			if (Files.isSymbolicLink(current)) throw new IOException("Invalid saved-name location.");
		}
	}
}
