package com.wwaypoints.client.label;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

public final class CustomIconFiles {
	private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "bmp", "gif", "tga");

	private CustomIconFiles() {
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
	 * Copies an image into the icon folder without touching the files already there: a taken name
	 * gets the next free one, such as "marker (2).png". Returns the saved name, or null when
	 * {@code source} is not a supported image file.
	 */
	public static String importImage(Path source, Path directory) throws IOException {
		if (source == null || !Files.isRegularFile(source)) return null;
		String name = source.getFileName().toString();
		if (!isSupportedImageName(name)) return null;
		Path target = directory.resolve(name);
		// Picking a file that is already in the folder needs no second copy.
		if (Files.exists(target) && Files.isSameFile(source, target)) {
			return target.toRealPath(LinkOption.NOFOLLOW_LINKS).getFileName().toString();
		}
		int dot = name.lastIndexOf('.');
		for (int copy = 2; ; copy++) {
			try {
				Files.copy(source, target);
				return target.getFileName().toString();
			} catch (FileAlreadyExistsException taken) {
				target = directory.resolve(name.substring(0, dot) + " (" + copy + ")" + name.substring(dot));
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
