package com.wwaypoints.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** Read-only inventory of waypoint saves, independent of Minecraft's world and server lists. */
public final class WaypointSaveCatalog {
	/** Set on an export when the save also has dimensions that no copy could be read from. */
	public static final String UNREADABLE_DIMENSIONS = "unreadableDimensions";
	private static final Pattern DIMENSION = Pattern.compile("[a-z0-9_.-]+_[a-z0-9_.-]+");
	private static final Pattern TIMESTAMP = Pattern.compile("\\.\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}(?:-\\d+)?$");
	private static final Set<String> RESERVED = Set.of("worlds", "config", "backups", "custom icons", "templates", "presets", "deleted saves");

	/** For flat legacy saves, directory is the primary JSON path rather than its shared parent. */
	public record Save(ModPaths.WorldKind kind, String worldId, Path directory, String title,
		String subtitle, int waypointCount) {}

	private record Source(ModPaths.WorldKind kind, String worldId, Path path, boolean flat, boolean legacy) {}

	private WaypointSaveCatalog() {}

	public static List<Save> list() throws IOException {
		List<Source> sources = new ArrayList<>();
		for (ModPaths.WorldKind kind : ModPaths.WorldKind.values()) {
			for (Path directory : children(root().resolve("Worlds").resolve(kind.folderName()))) {
				if (plainDirectory(directory)) sources.add(new Source(kind, directory.getFileName().toString(), directory, false, false));
			}
		}
		for (Path directory : children(root().resolve("worlds"))) {
			if (plainDirectory(directory) && !reserved(directory.getFileName().toString())) sources.add(legacy(directory, false));
		}
		Map<Path, Source> unique = new LinkedHashMap<>();
		for (Path path : children(root())) {
			String name = path.getFileName().toString();
			if (reserved(name)) continue;
			if (plainDirectory(path)) sources.add(legacy(path, false));
			else if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
				String primary = primaryName(name);
				if (primary != null && !reserved(primary.substring(0, primary.length() - 5))) {
					sources.add(legacy(path.resolveSibling(primary), true));
				}
			}
		}
		for (Path backup : children(root().resolve("backups"))) {
			String name = backup.getFileName().toString();
			if (!name.endsWith(".json")) continue;
			String stem = name.substring(0, name.length() - 5);
			String world = TIMESTAMP.matcher(stem).replaceFirst("");
			if (!world.equals(stem) && !reserved(world)) sources.add(legacy(root().resolve(world + ".json"), true));
		}
		List<Save> saves = new ArrayList<>();
		for (Source source : sources) unique.putIfAbsent(source.path(), source);
		for (Source source : unique.values()) {
			try {
				Map<String, WaypointStorage.LoadResult> dimensions = loadDimensions(source, new ArrayList<>());
				if (dimensions.isEmpty()) continue;
				int count = dimensions.values().stream().mapToInt(value -> value.waypoints().size()).sum();
				String title = source.worldId();
				if (!source.legacy() && source.kind() == ModPaths.WorldKind.SERVER) title = friendlyTitle(source.path(), title);
				title = WaypointSaveLabels.title(source.path(), title);
				String subtitle = source.kind().folderName() + (source.legacy() ? " · Legacy · " + root().relativize(source.path()) : " · " + source.worldId());
				saves.add(new Save(source.kind(), source.worldId(), source.path(), title, subtitle, count));
			} catch (UnsafeSaveException unsafe) {
				// Never offer a save whose primary or recovery paths traverse symbolic links.
			}
		}
		saves.sort(Comparator.comparing((Save save) -> save.kind().ordinal()).thenComparing(Save::title)
			.thenComparing(save -> save.directory().toString()));
		return List.copyOf(saves);
	}

	public static JsonObject export(Save save) throws IOException {
		if (save == null || save.directory() == null) throw new IOException("Missing waypoint save");
		Source source = validateSource(save);
		List<String> unreadable = new ArrayList<>();
		Map<String, WaypointStorage.LoadResult> loaded = loadDimensions(source, unreadable);
		if (loaded.isEmpty()) throw new IOException("The selected save has no readable dimension data");
		JsonObject dimensions = new JsonObject();
		for (var entry : loaded.entrySet()) {
			var value = entry.getValue();
			dimensions.add(entry.getKey(), WaypointStorageSerializer.buildLegacyRoot(value.waypoints(),
				value.clumpsById(), value.groupsById(), value.foldersById()));
		}
		JsonObject envelope = new JsonObject();
		envelope.addProperty("worldId", source.worldId());
		envelope.add("dimensions", dimensions);
		if (!unreadable.isEmpty()) {
			JsonArray names = new JsonArray();
			unreadable.forEach(names::add);
			envelope.add(UNREADABLE_DIMENSIONS, names);
		}
		return envelope;
	}

	public static void validate(Save save) throws IOException {
		if (save == null || save.directory() == null) throw new IOException("Missing waypoint save");
		if (loadDimensions(validateSource(save), new ArrayList<>()).isEmpty()) throw new IOException("The selected save has no readable dimension data");
	}

	private static Source validateSource(Save save) throws IOException {
		Path path = save.directory().toAbsolutePath().normalize();
		checkNoLinks(path);
		Path parent = path.getParent();
		Source source = null;
		for (ModPaths.WorldKind kind : ModPaths.WorldKind.values()) {
			if (root().resolve("Worlds").resolve(kind.folderName()).equals(parent)) {
				source = new Source(kind, path.getFileName().toString(), path, false, false);
			}
		}
		if (source == null && (root().resolve("worlds").equals(parent) || root().equals(parent))) {
			String name = path.getFileName().toString();
			boolean flat = root().equals(parent) && name.endsWith(".json");
			if (!reserved(flat ? name.substring(0, name.length() - 5) : name)) source = legacy(path, flat);
		}
		if (source == null || source.kind() != save.kind() || !source.worldId().equals(save.worldId())) {
			throw new IOException("Waypoint save is outside a recognized storage location");
		}
		return source;
	}

	private static Map<String, WaypointStorage.LoadResult> loadDimensions(Source source, List<String> unreadable) throws IOException {
		checkNoLinks(source.path());
		Map<String, Path> paths = new TreeMap<>();
		if (source.flat()) {
			paths.put("minecraft:overworld", source.path());
		} else {
			for (Path file : children(source.path())) {
				String name = primaryName(file.getFileName().toString());
				addDimension(paths, source.path(), name);
			}
			for (Path file : children(source.path().resolve("backups"))) {
				String name = file.getFileName().toString();
				if (!name.endsWith(".json")) continue;
				String stem = name.substring(0, name.length() - 5);
				String dimension = TIMESTAMP.matcher(stem).replaceFirst("");
				if (!dimension.equals(stem)) addDimension(paths, source.path(), dimension + ".json");
			}
		}
		Map<String, WaypointStorage.LoadResult> loaded = new TreeMap<>();
		for (var entry : paths.entrySet()) {
			Path primary = entry.getValue();
			List<Path> candidates = recoveryPaths(primary);
			boolean recognized = false;
			for (Path candidate : candidates) {
				checkNoLinks(candidate);
				if (recognizedJson(candidate)) recognized = true;
			}
			// Old folders can hold other JSON files, so only a recognized one counts as a damaged save there.
			WaypointStorage.LoadResult result = recognized ? WaypointStorage.tryLoadWithBackups(primary) : null;
			if (result != null) loaded.put(entry.getKey(), result);
			else if (recognized || !source.legacy()) unreadable.add(entry.getKey());
		}
		return loaded;
	}

	private static void addDimension(Map<String, Path> paths, Path directory, String filename) {
		if (filename == null) return;
		String stem = filename.substring(0, filename.length() - 5);
		String id = switch (stem) {
			case "overworld" -> "minecraft:overworld";
			case "nether" -> "minecraft:the_nether";
			case "end" -> "minecraft:the_end";
			default -> {
				int separator = stem.indexOf('_');
				yield DIMENSION.matcher(stem).matches() ? stem.substring(0, separator) + ":" + stem.substring(separator + 1) : null;
			}
		};
		if (id != null && (!paths.containsKey(id) || stem.startsWith("minecraft_"))) paths.put(id, directory.resolve(filename));
	}

	private static List<Path> recoveryPaths(Path primary) throws IOException {
		List<Path> paths = new ArrayList<>();
		paths.add(primary);
		paths.add(primary.resolveSibling(primary.getFileName() + ".bak"));
		paths.add(primary.resolveSibling(primary.getFileName() + ".pre-v11.bak"));
		String prefix = WaypointBackupStore.backupPrefix(primary);
		for (Path path : children(WaypointBackupStore.backupDir(primary))) {
			String name = path.getFileName().toString();
			if (WaypointBackupStore.isBackupOf(primary, path)) paths.add(path);
		}
		return paths;
	}

	private static boolean recognizedJson(Path path) {
		if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return false;
		try (var reader = Files.newBufferedReader(path)) {
			JsonElement element = JsonParser.parseReader(reader);
			if (element.isJsonArray()) {
				return element.getAsJsonArray().isEmpty() || element.getAsJsonArray().asList().stream()
					.allMatch(item -> item.isJsonObject() && item.getAsJsonObject().has("x") && item.getAsJsonObject().has("z"));
			}
			if (!element.isJsonObject()) return false;
			JsonObject object = element.getAsJsonObject();
			if (object.has("schema") && !"wwaypoints.dimension".equals(object.get("schema").getAsString())) return false;
			return (object.has("items") && object.get("items").isJsonArray())
				|| (object.has("waypoints") && object.get("waypoints").isJsonArray());
		} catch (IOException | RuntimeException invalid) {
			return false;
		}
	}

	private static String friendlyTitle(Path directory, String fallback) {
		Path metadata = directory.resolve("lan-profile.meta");
		try {
			checkNoLinks(metadata);
			if (!Files.isRegularFile(metadata) || Files.size(metadata) > 4096) return fallback;
			try (var reader = Files.newBufferedReader(metadata)) {
				JsonObject object = JsonParser.parseReader(reader).getAsJsonObject();
				String name = object.get("name").getAsString();
				return !name.isBlank() && name.length() <= 256 ? name : fallback;
			}
		} catch (IOException | RuntimeException invalid) { return fallback; }
	}

	private static String primaryName(String filename) {
		String name = filename;
		if (name.endsWith(".pre-v11.bak")) name = name.substring(0, name.length() - ".pre-v11.bak".length());
		else if (name.endsWith(".bak")) name = name.substring(0, name.length() - 4);
		return name.endsWith(".json") ? name : null;
	}

	private static Source legacy(Path path, boolean flat) {
		String name = path.getFileName().toString();
		String id = flat ? name.substring(0, name.length() - 5) : name;
		return new Source(id.startsWith("sp_") ? ModPaths.WorldKind.SINGLEPLAYER : ModPaths.WorldKind.SERVER, id, path, flat, true);
	}

	private static boolean reserved(String name) {
		String lower = name.toLowerCase(Locale.ROOT);
		return RESERVED.contains(lower) || lower.startsWith("wwaypoints") || lower.startsWith(".lan-copy-");
	}

	private static Path root() {
		return ModPaths.baseDir().toAbsolutePath().normalize();
	}

	private static boolean plainDirectory(Path path) {
		return Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(path);
	}

	private static List<Path> children(Path path) throws IOException {
		checkNoLinks(path);
		if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) return List.of();
		try (var stream = Files.list(path)) { return stream.sorted().toList(); }
	}

	private static void checkNoLinks(Path path) throws IOException {
		for (Path current = path.toAbsolutePath(); current != null; current = current.getParent()) {
			if (Files.isSymbolicLink(current)) throw new UnsafeSaveException();
		}
	}

	private static final class UnsafeSaveException extends IOException {
		private UnsafeSaveException() { super("Symbolic links are not supported for waypoint save discovery"); }
	}
}
