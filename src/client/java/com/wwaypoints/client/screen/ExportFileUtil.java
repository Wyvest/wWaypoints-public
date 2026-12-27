package com.wwaypoints.client.screen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;

final class ExportFileUtil {
	private ExportFileUtil() {
	}

	/**
	 * The file to write for a save dialog result. It may replace an existing file only when the dialog
	 * asked about that exact name, so not when the extension was added afterwards.
	 */
	record Target(Path path, boolean mayReplace) {
	}

	static Target saveTarget(FileDialogPick chosen, String ext) {
		Path output = ensureExtension(chosen.path(), ext);
		return new Target(output, chosen.replaceConfirmed() && output.equals(chosen.path()));
	}

	/** Throws {@link java.nio.file.FileAlreadyExistsException} instead of replacing an unapproved file. */
	static void writeText(Target target, String text) throws IOException {
		Path parent = target.path().toAbsolutePath().getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		if (target.mayReplace()) {
			Files.writeString(target.path(), text);
		} else {
			Files.writeString(target.path(), text, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
		}
	}

	static String alreadyExistsMessage(Path path) {
		return path.getFileName() + " already exists and was not replaced. Choose another name.";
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
