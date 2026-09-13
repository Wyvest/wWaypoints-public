package com.wwaypoints.client.sharing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** The same mod.version used in every loader's packaged metadata, without Minecraft suffixes. */
final class ClientReleaseVersion {
	private static final String RELEASE = load();
	private ClientReleaseVersion() { }
	static String current() { return RELEASE; }
	static String validated(String value) {
		return value != null && value.matches("[0-9][0-9A-Za-z.+_-]{0,47}") ? value : "";
	}
	private static String load() {
		try (var stream = ClientReleaseVersion.class.getResourceAsStream("/assets/wwaypoints/release-version.txt")) {
			return stream == null ? "" : validated(new String(stream.readNBytes(49), StandardCharsets.US_ASCII));
		} catch (IOException ignored) { return ""; }
	}
}
