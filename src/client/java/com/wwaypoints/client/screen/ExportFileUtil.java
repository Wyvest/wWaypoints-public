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
		return name.toLowerCase(Locale.ROOT).endsWith(ext.toLowerCase(Locale.ROOT)) ? path : path.resolveSibling(name + ext);
	}
}
