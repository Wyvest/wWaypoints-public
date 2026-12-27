package com.wwaypoints.client.label;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class CustomIconFiles {
	private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "bmp", "gif", "tga");

	private static final Map<String, String> BUNDLED_CUSTOM_ICONS = Map.of(
		"autopick.png", "assets/wwaypoints/textures/gui/icons/autopick.png",
		"supply_drop.png", "assets/wwaypoints/textures/gui/icons/supply_drop.png"
	);

	private CustomIconFiles() {
	}

	/** The built-in image that a name shows instead of a file in the icon folder, or null. */
	static String bundledPath(String name) {
		return BUNDLED_CUSTOM_ICONS.get(name.toLowerCase(Locale.ROOT));
	}

	public static boolean isSupportedImageName(String name) {
		return SUPPORTED_EXTENSIONS.contains(extension(name));
	}

	public static boolean isLocalImageFilename(String name) {
		return name != null && name.length() <= 255 && name.lastIndexOf('.') > 0
			&& isSupportedImageName(name)
			&& name.chars().noneMatch(c -> c < 32 || c == 127 || "\\/:*?\"<>|".indexOf(c) >= 0);
	}

	/**
	 * Copies an image into the icon folder without touching the files already there: a taken name,
	 * including a built-in icon's, gets the next free one, such as "marker (2).png". Returns the saved name, or null when
	 * {@code source} is not a supported image file.
	 */
	public static String importImage(Path source, Path directory) throws IOException {
		if (source == null || !Files.isRegularFile(source)) return null;
		String name = source.getFileName().toString();
		if (!isSupportedImageName(name)) return null;
		boolean bundled = bundledPath(name) != null;
		Path existing = directory.resolve(name);
		// Picking a file that is already in the folder needs no second copy.
		if (!bundled && Files.exists(existing) && Files.isSameFile(source, existing)) {
			return existing.toRealPath(LinkOption.NOFOLLOW_LINKS).getFileName().toString();
		}
		int dot = name.lastIndexOf('.');
		for (int copy = bundled ? 2 : 1; ; copy++) {
			String free = copy == 1 ? name : name.substring(0, dot) + " (" + copy + ")" + name.substring(dot);
			try {
				Files.copy(source, directory.resolve(free));
				return free;
			} catch (FileAlreadyExistsException taken) {
				// Try the next number.
			}
		}
	}

	/** A texture path of its own for every file name and frame; escaping keeps "a b.png" and "a_b.png" apart. */
	static String texturePath(String filename, int frame) {
		StringBuilder path = new StringBuilder(filename.length() + 8);
		for (char c : filename.toCharArray()) {
			if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '-' || c == '.') path.append(c);
			else path.append(String.format(Locale.ROOT, "_%04x", (int)c));
		}
		return path.append('/').append(frame).toString();
	}

	static String extension(String name) {
		if (name == null) {
			return "";
		}
		int dot = name.lastIndexOf('.');
		return dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
	}
}
