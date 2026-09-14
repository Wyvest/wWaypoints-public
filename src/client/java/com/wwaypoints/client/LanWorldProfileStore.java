package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** Local aliases for LAN world identities, independent of connection addresses. */
public final class LanWorldProfileStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Pattern MANAGED = Pattern.compile("lan_[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
	private static final Pattern DIMENSION = Pattern.compile("(?:[a-z0-9_.-]+_[a-z0-9_.-]+|overworld|nether|end)\\.json(?:\\.bak|\\.pre-v11\\.bak)?");
	private static final Pattern TIMESTAMP_BACKUP = Pattern.compile("(?:[a-z0-9_.-]+_[a-z0-9_.-]+|overworld|nether|end)\\.\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}(?:-\\d+)?\\.json");

	public record Profile(String safeName, boolean managed, String displayName) {}

	private LanWorldProfileStore() {}

	/** Returns a remembered selection without creating an automatic profile. */
	public static synchronized String selected(String identity) throws IOException {
		requireIdentity(identity);
		String name = readAliases().get(identity);
		if (name != null) profilePath(name);
		return name;
	}

	public static synchronized String resolve(String identity) throws IOException {
		requireIdentity(identity);
		Map<String, String> aliases = readAliases();
		String name = aliases.get(identity);
		if (name == null) {
			name = "lan_" + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
			profilePath(name);
			aliases.put(identity, name);
			writeAliases(aliases);
		} else {
			profilePath(name);
		}
		return name;
	}

	public static synchronized List<Profile> listProfiles() throws IOException {
		Path root = serverRoot();
		if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) return List.of();
		List<Profile> profiles = new ArrayList<>();
		try (var children = Files.list(root)) {
			for (Path child : children.toList()) {
				String name = child.getFileName().toString();
				if (!safeName(name) || name.startsWith(".lan-copy-")
					|| !Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(child)) continue;
				if (!dimensionFiles(child).isEmpty()) {
					boolean managed = isManagedName(name);
					String label = managed ? readLabel(child.resolve("lan-profile.meta")) : null;
					profiles.add(new Profile(name, managed, label != null ? label : name));
				}
			}
		}
		profiles.sort(Comparator.comparing(Profile::safeName));
		return List.copyOf(profiles);
	}

	/** Reuses managed profiles; address-based saves are copied without merging or editing their source. */
	public static synchronized String useExisting(String identity, String sourceName) throws IOException {
		requireIdentity(identity);
		Map<String, String> aliases = readAliases();
		Path source = profilePath(sourceName);
		if (listProfiles().stream().noneMatch(profile -> profile.safeName().equals(sourceName))) {
			throw new IOException("The selected waypoint profile is no longer available");
		}
		String name = sourceName;
		if (!isManagedName(sourceName)) {
			name = newName();
			Path destination = profilePath(name);
			Path staging = Files.createTempDirectory(serverRoot(), ".lan-copy-");
			try {
				List<Path> files = dimensionFiles(source);
				if (files.isEmpty()) throw new IOException("The selected waypoint profile has no dimension files");
				for (Path file : files) {
					checkNoSymlinks(file);
					Path copy = staging.resolve(copiedDimensionPath(source.relativize(file)));
					Files.createDirectories(copy.getParent());
					Files.copy(file, copy, StandardCopyOption.COPY_ATTRIBUTES, LinkOption.NOFOLLOW_LINKS);
					if (!Files.isRegularFile(copy, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid waypoint file");
				}
				// Same-parent rename publishes only a complete copy. Never replace an existing profile.
				Files.move(staging, destination);
			} finally {
				removeStaging(staging);
			}
		}
		aliases.put(identity, name);
		writeAliases(aliases);
		return name;
	}

	public static synchronized String createSeparate(String identity) throws IOException {
		requireIdentity(identity);
		Map<String, String> aliases = readAliases();
		String name = newName();
		Files.createDirectories(serverRoot());
		Files.createDirectory(profilePath(name));
		aliases.put(identity, name);
		writeAliases(aliases);
		return name;
	}

	public static boolean isManagedName(String name) {
		return name != null && MANAGED.matcher(name).matches();
	}

	/** Optional display metadata never participates in profile identity or storage paths. */
	public static synchronized void rememberLabel(String safeName, String label) throws IOException {
		if (!isManagedName(safeName)) throw new IOException("Only managed LAN profiles can have labels");
		Path path = profilePath(safeName).resolve("lan-profile.meta");
		checkNoSymlinks(path);
		checkNoSymlinks(path.resolveSibling(path.getFileName() + ".bak"));
		checkNoSymlinks(path.resolveSibling(path.getFileName() + ".tmp"));
		String normalized = normalizeLabel(label);
		if (normalized == null || normalized.equals(readLabel(path))) return;
		if (!AtomicJsonFile.write(path, GSON, Map.of("name", normalized))) {
			throw new IOException("Could not save LAN profile label");
		}
	}

	private static String readLabel(Path path) {
		try {
			checkNoSymlinks(path);
			if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 4096) return null;
			try (JsonReader reader = new JsonReader(Files.newBufferedReader(path))) {
				reader.setLenient(false);
				reader.beginObject();
				if (!reader.hasNext() || !"name".equals(reader.nextName()) || reader.peek() != JsonToken.STRING) return null;
				String label = normalizeLabel(reader.nextString());
				reader.endObject();
				return reader.peek() == JsonToken.END_DOCUMENT ? label : null;
			}
		} catch (IOException | IllegalStateException error) {
			return null;
		}
	}

	private static String normalizeLabel(String label) {
		if (label == null || label.isBlank()) return null;
		String normalized = label.strip().replaceAll("[\\p{Cntrl}]", " ");
		int end = Math.min(256, normalized.length());
		if (end < normalized.length() && Character.isHighSurrogate(normalized.charAt(end - 1))) end--;
		return normalized.substring(0, end);
	}

	private static String newName() throws IOException {
		String name;
		do {
			name = "lan_" + UUID.randomUUID();
		} while (Files.exists(profilePath(name), LinkOption.NOFOLLOW_LINKS));
		return name;
	}

	private static List<Path> dimensionFiles(Path directory) throws IOException {
		List<Path> files = new ArrayList<>();
		try (var children = Files.list(directory)) {
			for (Path child : children.toList()) {
				if (Files.isRegularFile(child, LinkOption.NOFOLLOW_LINKS)
					&& DIMENSION.matcher(child.getFileName().toString()).matches()) files.add(child);
			}
		}
		Path backups = directory.resolve("backups");
		if (Files.isDirectory(backups, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(backups)) {
			try (var children = Files.list(backups)) {
				children.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
					.filter(path -> TIMESTAMP_BACKUP.matcher(path.getFileName().toString()).matches()).forEach(files::add);
			}
		}
		return files;
	}

	private static Path copiedDimensionPath(Path relative) {
		String name = relative.getFileName().toString();
		for (String old : List.of("overworld", "nether", "end")) {
			if (name.startsWith(old + ".")) {
				String dimension = "overworld".equals(old) ? "minecraft_overworld" : "minecraft_the_" + old;
				return relative.resolveSibling(dimension + name.substring(old.length()));
			}
		}
		return relative;
	}

	private static Map<String, String> readAliases() throws IOException {
		Path path = registryPath();
		Path backup = path.resolveSibling(path.getFileName() + ".bak");
		if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS) && !Files.exists(backup, LinkOption.NOFOLLOW_LINKS)) {
			return new LinkedHashMap<>();
		}
		try {
			return readRegistry(path);
		} catch (IOException primaryError) {
			Map<String, String> restored;
			try {
				restored = readRegistry(backup);
			} catch (IOException backupError) {
				primaryError.addSuppressed(backupError);
				throw primaryError;
			}
			// Restore before AtomicJsonFile rotates backups, preserving the known-good backup.
			Path recovery = path.resolveSibling(path.getFileName() + ".recovering");
			checkNoSymlinks(recovery);
			try {
				Files.copy(backup, recovery, StandardCopyOption.REPLACE_EXISTING);
				try {
					Files.move(recovery, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
				} catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
					Files.move(recovery, path, StandardCopyOption.REPLACE_EXISTING);
				}
			} finally {
				Files.deleteIfExists(recovery);
			}
			return restored;
		}
	}

	private static Map<String, String> readRegistry(Path path) throws IOException {
		checkNoSymlinks(path);
		Map<String, String> result = new LinkedHashMap<>();
		try (JsonReader reader = new JsonReader(Files.newBufferedReader(path))) {
			reader.setLenient(false);
			reader.beginObject();
			while (reader.hasNext()) {
				String identity = reader.nextName();
				requireIdentity(identity);
				if (reader.peek() != JsonToken.STRING) throw new IOException("Invalid LAN profile registry value");
				String name = reader.nextString();
				if (!isManagedName(name) || result.putIfAbsent(identity, name) != null) {
					throw new IOException("Invalid LAN profile registry entry");
				}
			}
			reader.endObject();
			if (reader.peek() != JsonToken.END_DOCUMENT) throw new IOException("Trailing LAN profile registry content");
		} catch (IllegalStateException error) {
			throw new IOException("Invalid LAN profile registry", error);
		}
		return result;
	}

	private static void writeAliases(Map<String, String> aliases) throws IOException {
		Path path = registryPath();
		checkNoSymlinks(path.resolveSibling(path.getFileName() + ".bak"));
		checkNoSymlinks(path.resolveSibling(path.getFileName() + ".tmp"));
		if (!AtomicJsonFile.write(path, GSON, aliases)) throw new IOException("Could not save LAN profile registry");
	}

	private static Path registryPath() throws IOException {
		Path path = ModPaths.configDir().resolve("lan-world-profiles.json").toAbsolutePath().normalize();
		checkNoSymlinks(path);
		return path;
	}

	private static Path serverRoot() throws IOException {
		Path root = ModPaths.worldDir(ModPaths.WorldKind.SERVER, "unused").getParent().toAbsolutePath().normalize();
		checkNoSymlinks(root);
		return root;
	}

	private static Path profilePath(String name) throws IOException {
		if (!safeName(name)) throw new IOException("Unsafe waypoint profile name");
		Path root = serverRoot();
		Path path = root.resolve(name).normalize();
		if (!root.equals(path.getParent())) throw new IOException("Waypoint profile escapes server directory");
		checkNoSymlinks(path);
		if (Files.exists(path, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Waypoint profile is not a directory");
		}
		return path;
	}

	private static boolean safeName(String name) {
		return name != null && !name.isBlank() && !name.equals(".") && !name.equals("..")
			&& !name.endsWith(".") && name.equals(ModPaths.sanitizeForFilename(name));
	}

	private static void checkNoSymlinks(Path path) throws IOException {
		for (Path current = path.toAbsolutePath(); current != null; current = current.getParent()) {
			if (Files.isSymbolicLink(current)) throw new IOException("Symbolic links are not supported for LAN profiles");
		}
	}

	private static void requireIdentity(String identity) throws IOException {
		if (identity == null || identity.isBlank()) throw new IOException("Missing LAN world identity");
	}

	private static void removeStaging(Path staging) throws IOException {
		if (!Files.exists(staging, LinkOption.NOFOLLOW_LINKS)) return;
		try (var paths = Files.walk(staging)) {
			for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
		}
	}
}
