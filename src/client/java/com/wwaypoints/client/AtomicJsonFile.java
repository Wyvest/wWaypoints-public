package com.wwaypoints.client;

import com.google.gson.Gson;
import org.slf4j.Logger;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Shared crash-resistant JSON persistence: write a temporary file, preserve the
 * previous file as a backup, then replace the destination atomically when the
 * filesystem supports it.
 */
public final class AtomicJsonFile {
	private AtomicJsonFile() {
	}

	public static boolean write(Path path, Gson gson, Object value) {
		return write(path, gson, value, null, "JSON");
	}

	public static boolean write(Path path, Gson gson, Object value, Logger logger, String description) {
		if (path == null || gson == null) {
			return false;
		}
		String label = description == null || description.isBlank() ? "JSON" : description;
		Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
		Path bak = path.resolveSibling(path.getFileName() + ".bak");
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			try (BufferedWriter writer = Files.newBufferedWriter(tmp)) {
				gson.toJson(value, writer);
			}
			if (Files.exists(path)) {
				try {
					Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
				} catch (IOException ignored) {
					// A backup failure should not prevent saving the new value.
				}
			}
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException atomicMoveError) {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			}
			return true;
		} catch (IOException error) {
			if (logger != null) {
				logger.warn("Failed to save {} to {}", label, path, error);
			}
			try {
				Files.deleteIfExists(tmp);
			} catch (IOException cleanupError) {
				if (logger != null) {
					logger.warn("Failed to clean up temporary {} file {}", label, tmp, cleanupError);
				}
			}
			return false;
		}
	}
}
