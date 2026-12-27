package com.wwaypoints.client;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Portable user data only. Authentication and transport state are deliberately outside the allowlist. */
public final class FullBackupArchive {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    static final long MAX_FILE = 64L * 1024 * 1024, MAX_TOTAL = 512L * 1024 * 1024;
    static final int MAX_FILES = 10000;
    private static final Set<String> CONFIG = Set.of("wwaypoints.json", "wwaypoints_label_presets.json",
        "wwaypoints_templates.json", "lan-world-profiles.json", "world-save-labels.json", "backup-keybindings.json");
    private static final Set<String> REQUIRED = Set.of("config/wwaypoints.json", "config/wwaypoints_label_presets.json", "config/wwaypoints_templates.json");
    private FullBackupArchive() {}

    static boolean allowed(String name) {
        if (name == null || name.length() > 512 || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0 || name.startsWith("/")) return false;
        for (String part : name.split("/", -1)) {
            if (part.isBlank() || part.equals(".") || part.equals("..") || part.endsWith(".") || part.endsWith(" ") || part.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?")) return false;
        }
        if (name.startsWith("config/Custom Icons/")) return name.matches("(?i).*\\.(png|jpg|jpeg|bmp|gif|tga)");
        if (name.equals("config/colors/waypoint_menu_palettes.json")) return true;
        if (name.startsWith("config/")) return CONFIG.contains(name.substring(7));
        return (name.startsWith("Worlds/") || name.startsWith("worlds/") || name.startsWith("Deleted Saves/"))
            && name.matches("(?i).*\\.(json|bak)") || legacyPath(name);
    }

    static boolean legacyPath(String name) {
        return !name.startsWith("config/") && !name.startsWith("Worlds/") && !name.startsWith("worlds/") && !name.startsWith("Deleted Saves/") && name.matches("[^/]+(/[^/]+){0,2}\\.(json|bak)");
    }

    static boolean legacyContent(byte[] bytes) {
        try {
            JsonElement el = JsonParser.parseString(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
            if (el.isJsonObject()) return el.getAsJsonObject().has("items") || el.getAsJsonObject().has("waypoints");
            return el.isJsonArray() && el.getAsJsonArray().size() > 0 && el.getAsJsonArray().get(0).isJsonObject() && el.getAsJsonArray().get(0).getAsJsonObject().has("x");
        } catch (RuntimeException e) { return false; }
    }

    public static void create(Path data, Path archive) throws IOException {
        create(data, archive, true, true);
    }

    /** Fails with {@link FileAlreadyExistsException} unless the player approved replacing this exact file. */
    public static void create(Path data, Path archive, boolean mayReplace) throws IOException {
        create(data, archive, true, mayReplace);
    }

    static void createRecovery(Path data, Path archive) throws IOException {
        try { create(data, archive, true, true); }
        catch (IOException incomplete) { create(data, archive, false, true); }
    }

    private static void create(Path data, Path archive, boolean complete, boolean mayReplace) throws IOException {
        data = data.toAbsolutePath().normalize();
        archive = archive.toAbsolutePath().normalize();
        if (archive.startsWith(data)) throw new IOException("Save the backup outside the wwaypoints data folder.");
        if (!mayReplace && Files.exists(archive)) throw new FileAlreadyExistsException(archive.toString());
        Files.createDirectories(archive.getParent());
        Path temporary = Files.createTempFile(archive.getParent(), ".wwbackup-", ".tmp");
        JsonObject files = new JsonObject();
        Set<String> names = new HashSet<>();
        long total = 0;
        try {
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temporary))) {
                if (Files.exists(data)) try (var paths = Files.walk(data)) {
                    for (Path file : paths.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).sorted().toList()) {
                        String name = data.relativize(file).toString().replace('\\', '/');
                        if (name.equals(BackupKeybindings.FILE)) continue;
                        if (!allowed(name)) continue;
                        checkParents(data, file);
                        if (!names.add(name.toLowerCase(Locale.ROOT)) || names.size() > MAX_FILES) throw new IOException("Too many or ambiguous backup files.");
                        byte[] bytes = readBounded(Files.newInputStream(file), MAX_FILE);
                        if (legacyPath(name) && !legacyContent(bytes)) continue;
                        total += bytes.length;
                        if (total > MAX_TOTAL) throw new IOException("Backup exceeds 512 MiB.");
                        if (complete) validateContent(name, bytes);
                        writeEntry(zip, files, name, bytes);
                    }
                }
                byte[] bindings = BackupKeybindings.capture(data, complete);
                if (files.size() >= MAX_FILES || total + bindings.length > MAX_TOTAL) throw new IOException("Backup exceeds limits.");
                writeEntry(zip, files, BackupKeybindings.FILE, bindings);
                if (complete) requireCore(files);
                JsonObject manifest = new JsonObject();
                manifest.addProperty("format", "wwaypoints.backup");
                manifest.addProperty("version", 1);
                manifest.addProperty("complete", complete);
                manifest.addProperty("createdAt", java.time.Instant.now().toString());
                manifest.add("files", files);
                zip.putNextEntry(new ZipEntry("manifest.json"));
                byte[] manifestBytes = JSON.toJson(manifest).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (manifestBytes.length > 4 * 1024 * 1024) throw new IOException("Backup manifest exceeds size limit.");
                zip.write(manifestBytes);
                zip.closeEntry();
            }
            if (mayReplace) Files.move(temporary, archive, StandardCopyOption.REPLACE_EXISTING);
            else Files.move(temporary, archive);
        } finally { Files.deleteIfExists(temporary); }
    }

    /** Extract only into a fresh empty directory, never into live data. */
    public static void extract(Path archive, Path stage) throws IOException {
        if (Files.exists(stage)) throw new IOException("Restore staging directory already exists.");
        Files.createDirectories(stage);
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            if (zip.size() > MAX_FILES + 1) throw new IOException("Too many archive entries.");
            ZipEntry manifestEntry = zip.getEntry("manifest.json");
            if (manifestEntry == null) throw new IOException("Missing backup manifest.");
            JsonObject manifest;
            try {
                manifest = JsonParser.parseString(new String(readBounded(zip.getInputStream(manifestEntry), 4 * 1024 * 1024), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                if (!"wwaypoints.backup".equals(manifest.get("format").getAsString()) || manifest.get("version").getAsInt() != 1) throw new IOException("Unsupported backup format.");
            } catch (RuntimeException e) { throw new IOException("Invalid backup manifest.", e); }
            if (!manifest.has("complete") || !manifest.get("complete").getAsBoolean()) throw new IOException("This recovery archive is incomplete; use its preserved original directory for manual recovery.");
            JsonObject files = manifest.getAsJsonObject("files");
            requireCore(files);
            Set<String> seen = new HashSet<>(), portable = new HashSet<>();
            long total = 0;
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String fullName = entry.getName();
                if (!seen.add(fullName) || entry.isDirectory()) throw new IOException("Duplicate or directory entry.");
                if (fullName.equals("manifest.json")) continue;
                if (!fullName.startsWith("data/")) throw new IOException("Unexpected archive entry.");
                String name = fullName.substring(5);
                if (!allowed(name) || !portable.add(name.toLowerCase(Locale.ROOT)) || !files.has(name)) throw new IOException("Invalid backup path: " + name);
                JsonObject info = files.getAsJsonObject(name);
                byte[] bytes = readBounded(zip.getInputStream(entry), MAX_FILE);
                total += bytes.length;
                if (total > MAX_TOTAL || info.get("size").getAsLong() != bytes.length || !hash(bytes).equals(info.get("sha256").getAsString())) throw new IOException("Backup integrity check failed.");
                validateContent(name, bytes);
                Path out = stage.resolve(name).normalize();
                if (!out.startsWith(stage)) throw new IOException("Invalid restore path.");
                Files.createDirectories(out.getParent());
                Files.write(out, bytes, StandardOpenOption.CREATE_NEW);
            }
            if (seen.size() != files.size() + 1) throw new IOException("Incomplete backup archive.");
        } catch (Exception e) {
            deleteTree(stage);
            if (e instanceof IOException io) throw io;
            throw new IOException("Invalid backup archive.", e);
        }
    }

    private static void writeEntry(ZipOutputStream zip, JsonObject files, String name, byte[] bytes) throws IOException {
        JsonObject info = new JsonObject();
        info.addProperty("size", bytes.length);
        info.addProperty("sha256", hash(bytes));
        files.add(name, info);
        zip.putNextEntry(new ZipEntry("data/" + name));
        zip.write(bytes);
        zip.closeEntry();
    }

    private static void requireCore(JsonObject files) throws IOException {
        if (files == null || files.size() > MAX_FILES || !files.keySet().containsAll(REQUIRED)) throw new IOException("Backup must contain settings, presets and templates.");
        for (String name : files.keySet()) if (!allowed(name)) throw new IOException("Invalid manifest path.");
    }

    private static void validateContent(String name, byte[] bytes) throws IOException {
        if (legacyPath(name) && !legacyContent(bytes)) throw new IOException("Unrecognized legacy waypoint file.");
        if (!name.endsWith(".json")) return;
        try {
            JsonElement value = JsonParser.parseString(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
            if (name.equals(BackupKeybindings.FILE)) BackupKeybindings.validate(value.getAsJsonObject());
            if (!value.isJsonObject() && !value.isJsonArray()) throw new IOException("Invalid JSON data: " + name);
            if (!name.startsWith("config/") && !legacyPath(name) && !value.isJsonArray()) {
                if (!value.isJsonObject() || !(value.getAsJsonObject().has("items") || value.getAsJsonObject().has("waypoints"))) throw new IOException("Invalid waypoint dimension: " + name);
                JsonObject dimension = value.getAsJsonObject();
                if (dimension.has("items")) {
                    if (!dimension.get("items").isJsonArray()) throw new IOException("Invalid dimension items.");
                    WaypointStorageV10Reader.expandedItems(dimension);
                } else if (!dimension.get("waypoints").isJsonArray()) throw new IOException("Invalid legacy dimension.");
            }
            if (REQUIRED.contains(name) && !value.isJsonObject()) throw new IOException("Invalid library/settings: " + name);
            if (name.equals("config/wwaypoints_label_presets.json") && (!value.getAsJsonObject().has("myPresets") || !value.getAsJsonObject().get("myPresets").isJsonArray())) throw new IOException("Invalid preset library.");
            if (name.equals("config/wwaypoints_templates.json") && (!value.getAsJsonObject().has("templates") || !value.getAsJsonObject().get("templates").isJsonArray())) throw new IOException("Invalid template library.");
            if (name.equals("config/wwaypoints.json")) {
                JsonObject config = value.getAsJsonObject();
                if (!config.has("saveMigrationVersion") || !config.get("saveMigrationVersion").isJsonPrimitive() || !config.getAsJsonPrimitive("saveMigrationVersion").isNumber() || config.get("saveMigrationVersion").getAsInt() != SaveMigration.CURRENT_SAVE_MIGRATION_VERSION) throw new IOException("Incomplete settings migration state.");
                for (String flag : List.of("scaleCurvesTunedV3", "scaleAnchorsInstalledV1", "scaleAnchorsInstalledV2")) {
                    if (!config.has(flag) || !config.get(flag).isJsonPrimitive() || !config.getAsJsonPrimitive(flag).isBoolean() || !config.get(flag).getAsBoolean()) throw new IOException("Backup requires completed preset migrations.");
                }
                if (JSON.fromJson(config, ModConfig.class) == null) throw new IOException("Invalid settings.");
            }
            if (name.equals("config/wwaypoints_label_presets.json")) {
                JsonObject library = value.getAsJsonObject();
                if (!library.has("formatVersion") || library.get("formatVersion").getAsInt() != 1) throw new IOException("Unsupported preset library.");
                Set<String> ids = new HashSet<>();
                for (JsonElement element : library.getAsJsonArray("myPresets")) {
                    var preset = JSON.fromJson(element, com.wwaypoints.client.label.preset.LabelPreset.class);
                    if (preset == null || preset.id == null || preset.id.isBlank() || !ids.add(preset.id) || preset.name == null || preset.composition == null || preset.globals == null) throw new IOException("Invalid preset entry.");
                }
            }
            if (name.equals("config/wwaypoints_templates.json")) {
                JsonObject library = value.getAsJsonObject();
                if (!library.has("formatVersion") || library.get("formatVersion").getAsInt() != 1) throw new IOException("Unsupported template library.");
                for (JsonElement element : library.getAsJsonArray("templates")) {
                    WaypointTemplates.Template template = JSON.fromJson(element, WaypointTemplates.Template.class);
                    if (template == null || !WaypointTemplates.normalizeLoadedTemplate(template)) throw new IOException("Invalid template entry.");
                }
            }
        } catch (RuntimeException e) { throw new IOException("Corrupt JSON data: " + name, e); }
    }

    static void checkParents(Path root, Path file) throws IOException {
        for (Path p = file; p != null && p.startsWith(root); p = p.getParent()) if (Files.isSymbolicLink(p)) throw new IOException("Symbolic links are not supported in backups.");
    }

    private static byte[] readBounded(InputStream input, long limit) throws IOException {
        try (input; ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            long size = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                size += count;
                if (size > limit) throw new IOException("Archive entry exceeds size limit.");
                bytes.write(buffer, 0, count);
            }
            return bytes.toByteArray();
        }
    }

    private static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) return;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }
}
