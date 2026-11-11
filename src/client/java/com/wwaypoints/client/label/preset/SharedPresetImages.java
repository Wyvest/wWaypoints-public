package com.wwaypoints.client.label.preset;

import com.google.gson.*;
import com.wwaypoints.client.ModPaths;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import javax.imageio.ImageIO;

/** Referenced original images only, bounded before decoding and installed without overwriting. */
final class SharedPresetImages {
    private static final int MAX_IMAGE_BYTES = 40 * 1024;
    private SharedPresetImages() {}

    static void capture(JsonObject preset) {
        JsonObject images = new JsonObject();
        for (String key : new String[]{"composition", "originComposition"}) {
            JsonObject icon = icon(preset, key);
            if (icon == null) continue;
            if (!icon.has("source") || !"CUSTOM".equals(icon.get("source").getAsString())) { icon.remove("customIconFile"); continue; }
            String original = icon.has("customIconFile") ? icon.get("customIconFile").getAsString() : "";
            if (!safeLocalName(original)) throw new IllegalArgumentException("Custom image must be a file in Custom Icons.");
            try {
                byte[] bytes;
                Path folder = ModPaths.customIconsDir().toAbsolutePath().normalize();
                Path path = folder.resolve(original);
                if (Files.isSymbolicLink(folder) || Files.isSymbolicLink(path)) throw new IOException("Linked custom images cannot be shared.");
                if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    if (!path.toRealPath().startsWith(folder.toRealPath())) throw new IOException("Custom image escapes its folder.");
                    try (InputStream in = Files.newInputStream(path)) { bytes = in.readNBytes(MAX_IMAGE_BYTES + 1); }
                } else {
                    if (!Set.of("autopick.png", "supply_drop.png").contains(original)) throw new IOException("Referenced custom image is missing.");
                    try (InputStream in = SharedPresetImages.class.getClassLoader().getResourceAsStream("assets/wwaypoints/textures/gui/icons/" + original)) {
                        if (in == null) throw new IOException("Referenced image is missing.");
                        bytes = in.readNBytes(MAX_IMAGE_BYTES + 1);
                    }
                }
                String extension = original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
                validateImage(bytes, extension);
                String name = "shared-" + hash(bytes) + "." + extension;
                images.addProperty(name, Base64.getEncoder().encodeToString(bytes));
                icon.addProperty("customIconFile", name);
            } catch (Exception error) { throw new IllegalArgumentException("Cannot share custom image: " + error.getMessage(), error); }
        }
        if (!images.entrySet().isEmpty()) preset.add("customIcons", images);
    }

    static Map<String, byte[]> validate(JsonObject preset) {
        Map<String, byte[]> result = new LinkedHashMap<>();
        if (preset.has("customIcons")) {
            if (!preset.get("customIcons").isJsonObject()) throw new IllegalArgumentException("Invalid custom image bundle.");
            JsonObject images = preset.getAsJsonObject("customIcons");
            if (images.size() > 2) throw new IllegalArgumentException("Too many custom images.");
            for (var entry : images.entrySet()) {
                String name = entry.getKey();
                if (!name.matches("shared-[a-f0-9]{64}\\.(png|jpg|jpeg|bmp|gif|tga)")) throw new IllegalArgumentException("Invalid shared image name.");
                if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Invalid shared image data.");
                String encoded = entry.getValue().getAsString();
                if (encoded.length() > ((MAX_IMAGE_BYTES + 2) / 3) * 4) throw new IllegalArgumentException("Custom image exceeds 40 KiB.");
                byte[] bytes;
                try { bytes = Base64.getDecoder().decode(encoded); }
                catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Invalid custom image encoding."); }
                String extension = name.substring(name.lastIndexOf('.') + 1);
                validateImage(bytes, extension);
                if (!name.equals("shared-" + hash(bytes) + "." + extension)) throw new IllegalArgumentException("Shared image checksum mismatch.");
                result.put(name, bytes);
            }
        }
        Set<String> referenced = new HashSet<>();
        for (String key : new String[]{"composition", "originComposition"}) {
            JsonObject icon = icon(preset, key);
            if (icon == null) continue;
            if (icon.has("source") && "CUSTOM".equals(icon.get("source").getAsString())) {
                String name = icon.has("customIconFile") ? icon.get("customIconFile").getAsString() : "";
                if (!result.containsKey(name)) throw new IllegalArgumentException("Referenced custom image is missing from the request.");
                referenced.add(name);
            } else if (icon.has("customIconFile") && !icon.get("customIconFile").getAsString().isBlank()) {
                throw new IllegalArgumentException("Unexpected local custom image path.");
            }
        }
        if (!referenced.equals(result.keySet())) throw new IllegalArgumentException("Unreferenced custom images are not accepted.");
        return result;
    }

    static void install(JsonObject preset) throws IOException {
        Map<String, byte[]> images = validate(preset);
        if (images.isEmpty()) return;
        Path folder = ModPaths.customIconsDir().toAbsolutePath().normalize();
        Files.createDirectories(folder);
        if (!folder.toRealPath().startsWith(ModPaths.configDir().toRealPath()) || Files.isSymbolicLink(folder)) throw new IOException("Linked custom image folder is not allowed.");
        for (var image : images.entrySet()) {
            Path path = folder.resolve(image.getKey());
            if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
                if (Files.isSymbolicLink(path) || Files.size(path) != image.getValue().length || !Arrays.equals(Files.readAllBytes(path), image.getValue()))
                    throw new IOException("A different file already occupies the shared image name. No file was overwritten.");
                continue;
            }
            Path temporary = Files.createTempFile(folder, ".preset-image-", ".tmp");
            try {
                Files.write(temporary, image.getValue());
                // No REPLACE_EXISTING: a concurrent writer cannot lose an image.
                Files.move(temporary, path);
            } finally { Files.deleteIfExists(temporary); }
        }
    }

    private static boolean safeLocalName(String name) {
        return name != null && name.length() <= 255 && !name.contains("/") && !name.contains("\\") && !name.contains(":") && !name.equals(".") && !name.equals("..") && name.contains(".");
    }
    private static JsonObject icon(JsonObject preset, String key) {
        if (!preset.has(key) || !preset.get(key).isJsonObject()) return null;
        JsonObject composition = preset.getAsJsonObject(key);
        return composition.has("icon") && composition.get("icon").isJsonObject() ? composition.getAsJsonObject("icon") : null;
    }
    private static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    private static void validateImage(byte[] bytes, String extension) {
        if (bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) throw new IllegalArgumentException("Custom image exceeds 40 KiB.");
        if (!Set.of("png", "jpg", "jpeg", "bmp", "gif", "tga").contains(extension)) throw new IllegalArgumentException("Unsupported custom image type.");
        try {
            if (extension.equals("tga")) { validateTga(bytes); return; }
            try (var stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) throw new IOException("Invalid image content.");
                var reader = readers.next();
                try {
                    reader.setInput(stream);
                    String type = reader.getFormatName().toLowerCase(Locale.ROOT);
                    if (!(type.equals(extension) || type.equals("jpeg") && extension.equals("jpg"))) throw new IOException("Image type does not match its name.");
                    int frames = reader.getNumImages(true);
                    if (frames < 1 || frames > 32) throw new IOException("Custom images support at most 32 frames.");
                    long pixels = 0;
                    for (int frame = 0; frame < frames; frame++) {
                        int width = reader.getWidth(frame), height = reader.getHeight(frame);
                        dimensions(width, height);
                        pixels += (long) width * height;
                        if (pixels > 512L * 512) throw new IOException("Custom image expands beyond 262144 pixels.");
                        if (reader.read(frame) == null) throw new IOException("Invalid image content.");
                    }
                } finally { reader.dispose(); }
            }
        } catch (IOException error) { throw new IllegalArgumentException("Invalid or oversized custom image: " + error.getMessage(), error); }
    }
    private static void dimensions(int width, int height) throws IOException {
        if (width < 1 || height < 1 || width > 512 || height > 512) throw new IOException("Custom image dimensions must be between 1 and 512 pixels.");
    }
    private static void validateTga(byte[] bytes) throws IOException {
        if (bytes.length < 18 || bytes[1] != 0 || !(bytes[2] == 2 || bytes[2] == 10) || !(bytes[16] == 24 || bytes[16] == 32)) throw new IOException("Unsupported TGA image.");
        int width = (bytes[12] & 255) | (bytes[13] & 255) << 8, height = (bytes[14] & 255) | (bytes[15] & 255) << 8;
        dimensions(width, height);
        int remaining = width * height, offset = 18 + (bytes[0] & 255), pixelBytes = bytes[16] / 8;
        if (bytes[2] == 2) { if ((long) offset + (long) remaining * pixelBytes > bytes.length) throw new IOException("Truncated TGA image."); return; }
        while (remaining > 0) {
            if (offset >= bytes.length) throw new IOException("Truncated TGA image.");
            int packet = bytes[offset++] & 255, count = (packet & 127) + 1;
            if (count > remaining) throw new IOException("Invalid TGA packet.");
            offset += ((packet & 128) == 0 ? count : 1) * pixelBytes;
            if (offset > bytes.length) throw new IOException("Truncated TGA image.");
            remaining -= count;
        }
    }
}
