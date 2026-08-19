package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatreonAuthStoreTest {
	@TempDir
	Path tempDirectory;

	@Test
	void storesAndClearsOnlyAnOpaqueClientSessionToken() throws Exception {
		Path path = tempDirectory.resolve("config").resolve("wwaypoints-sharing.json");
		PatreonAuthStore store = new PatreonAuthStore(path);
		String token = "opaque-client-session-token-1234567890";

		assertTrue(store.saveToken(token));
		assertEquals(token, store.loadToken());
		String json = Files.readString(path);
		assertTrue(json.contains("sessionToken"));
		assertFalse(json.contains("access_token"));
		assertFalse(json.contains("refresh_token"));

		store.clear();
		assertEquals("", store.loadToken());
		assertFalse(Files.exists(path));
	}

	@Test
	void rejectsMalformedStoredTokens() throws Exception {
		Path path = tempDirectory.resolve("wwaypoints-sharing.json");
		Files.writeString(path, "{\"sessionToken\":\"short\"}");

		assertEquals("", new PatreonAuthStore(path).loadToken());
	}
}
