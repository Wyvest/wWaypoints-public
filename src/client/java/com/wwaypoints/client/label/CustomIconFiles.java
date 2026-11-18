package com.wwaypoints.client.label;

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

	static String extension(String name) {
		if (name == null) {
			return "";
		}
		int dot = name.lastIndexOf('.');
		return dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
	}
}
