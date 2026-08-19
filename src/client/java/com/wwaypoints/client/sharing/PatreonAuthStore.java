package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.wwaypoints.client.AtomicJsonFile;
import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

final class PatreonAuthStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int MAX_TOKEN_LENGTH = 512;
	private final Path path;

	PatreonAuthStore() {
		this(FabricLoader.getInstance().getConfigDir().resolve("wwaypoints-sharing.json"));
	}

	PatreonAuthStore(Path path) {
		this.path = path;
	}

	String loadToken() {
		if (path == null || !Files.isRegularFile(path)) {
			return "";
		}
		try (BufferedReader reader = Files.newBufferedReader(path)) {
			StoredAuth stored = GSON.fromJson(reader, StoredAuth.class);
			return sanitizeToken(stored != null ? stored.sessionToken : null);
		} catch (Exception ignored) {
			return "";
		}
	}

	boolean saveToken(String token) {
		String sanitized = sanitizeToken(token);
		if (sanitized.isEmpty()) {
			return false;
		}
		boolean saved = AtomicJsonFile.write(path, GSON, new StoredAuth(sanitized));
		if (saved) {
			restrictPermissions();
		}
		return saved;
	}

	void clear() {
		try {
			Files.deleteIfExists(path);
			Files.deleteIfExists(path.resolveSibling(path.getFileName() + ".bak"));
		} catch (Exception ignored) {
		}
	}

	private void restrictPermissions() {
		try {
			Files.setPosixFilePermissions(path, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
		} catch (UnsupportedOperationException ignored) {
			// Windows protects the file through the user's profile ACL.
		} catch (Exception ignored) {
		}
	}

	private static String sanitizeToken(String token) {
		if (token == null) {
			return "";
		}
		String value = token.trim();
		if (value.length() < 32 || value.length() > MAX_TOKEN_LENGTH || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
			return "";
		}
		return value;
	}

	private static final class StoredAuth {
		@SuppressWarnings("unused")
		String sessionToken;

		StoredAuth(String sessionToken) {
			this.sessionToken = sessionToken;
		}
	}
}
