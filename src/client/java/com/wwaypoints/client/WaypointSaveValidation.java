package com.wwaypoints.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Set;

/** Remember only successful checks of exact file contents, never filenames, timestamps or loaded worlds. */
final class WaypointSaveValidation {
	private static final int MAX_RECENT_CHECKS = 32;
	private static final Set<String> VALIDATED = new LinkedHashSet<>();

	private WaypointSaveValidation() {
	}

	// Always decode new output with the normal reader before replacing a player's file.
	static boolean validateStaged(Path path) {
		try (DigestInputStream input = open(path);
			 BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8.newDecoder()))) {
			if (WaypointStorage.readDimension(reader) == null) return false;
			remember(fingerprint(input));
			return true;
		} catch (IOException e) {
			return false;
		}
	}

	// A backup may have been edited externally, even in the same clock tick and with the same size.
	static boolean isLoadable(Path path) {
		try {
			String id = contentId(path);
			if (id.isEmpty()) return false;
			if (known(id)) return true;
		} catch (IOException e) {
			return false;
		}
		return validateStaged(path);
	}

	// An absent primary and an unreadable primary must never compare equal.
	static String contentId(Path path) throws IOException {
		try (DigestInputStream input = open(path)) {
			input.transferTo(OutputStream.nullOutputStream());
			return fingerprint(input);
		} catch (NoSuchFileException absent) {
			return "";
		}
	}

	private static DigestInputStream open(Path path) throws IOException {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return new DigestInputStream(Files.newInputStream(path), digest);
		} catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException(impossible);
		}
	}

	private static String fingerprint(DigestInputStream input) {
		return HexFormat.of().formatHex(input.getMessageDigest().digest());
	}

	private static synchronized boolean known(String fingerprint) {
		return VALIDATED.contains(fingerprint);
	}

	private static synchronized void remember(String fingerprint) {
		if (VALIDATED.add(fingerprint) && VALIDATED.size() > MAX_RECENT_CHECKS) {
			VALIDATED.remove(VALIDATED.iterator().next());
		}
	}
}
