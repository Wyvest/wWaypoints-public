package com.wwaypoints.client.screen;

import java.nio.file.Path;
import java.util.Locale;

final class ExportFileUtil {
	private ExportFileUtil() {
	}

	static Path ensureExtension(Path path, String ext) {
		if (path == null) {
			return null;
		}
		if (ext == null || ext.isBlank()) {
			return path;
		}
		String name = path.getFileName() != null ? path.getFileName().toString() : "";
		return hasExtension(name, ext) ? path : path.resolveSibling(name + ext);
	}

	static boolean hasExtension(String name, String ext) {
		if (name == null || ext == null || ext.isBlank()) {
			return false;
		}
		return name.toLowerCase(Locale.ROOT).endsWith(ext.toLowerCase(Locale.ROOT));
	}
}
