package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.net.URI;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class SharingBackendTest {
	@TempDir Path config;

	@Test void defaultEndpointWorksWithoutAnInitializedGameLoader() {
		assertEquals(URI.create("https://api.wsmoothie.com/api/v3/sharing/"),
			SharingBackend.endpoint("/api/v1/sharing/"));
	}

	@Test void explicitOverrideFailsClosedWhenTheGameLoaderCannotBeInspected() {
		assertThrows(IllegalStateException.class,
			() -> SharingBackend.configuredOrigin("https://dev.example", () -> { throw new IllegalStateException("no loader"); }));
		assertEquals(URI.create("https://api.wsmoothie.com"),
			SharingBackend.configuredOrigin(null, () -> { throw new AssertionError("default must not inspect loader"); }));
	}

	@Test void installedClientsIgnoreOverridesAndKeepExistingTokenPath() {
		URI origin = SharingBackend.select("http://unsafe.invalid", false);
		assertEquals(URI.create("https://api.wsmoothie.com"), origin);
		assertEquals(config.resolve("wwaypoints-sharing.json"), SharingBackend.authPath(config, origin));
	}

	@Test void developmentOriginsAreNormalizedAndWebSocketsFollowTheSelectedOrigin() {
		URI origin = SharingBackend.select("https://DEV.example:443/", true);
		assertEquals(URI.create("https://dev.example"), origin);
		assertEquals(URI.create("wss://dev.example/api/v1/sharing/events"), SharingBackend.events(origin));
		URI local = SharingBackend.select("http://127.0.0.1:18081", true);
		assertEquals(URI.create("ws://127.0.0.1:18081/api/v1/sharing/events"), SharingBackend.events(local));
		assertEquals(URI.create("http://[::1]:8080"), SharingBackend.select("http://[::1]:8080/", true));
	}

	@Test void rejectsInsecureRemoteOriginsAndEmbeddedCredentialsOrPaths() {
		for (String invalid : new String[] {"http://dev.example", "https://user:secret@dev.example",
			"https://dev.example/api", "https://dev.example?x=1", "https://dev.example#x", "ftp://localhost", "https://dev.example:0"}) {
			assertThrows(IllegalArgumentException.class, () -> SharingBackend.select(invalid, true));
		}
	}

	@Test void loginLinksCannotEscapeTheBackendOrigin() {
		URI origin = SharingBackend.select("https://dev.example:8443", true);
		assertTrue(SharingBackend.sameOrigin(origin, URI.create("https://dev.example:8443/login?state=example")));
		for (String invalid : new String[] {"https://dev.example/login", "http://dev.example:8443/login",
			"https://other.example:8443/login", "https://user@dev.example:8443/login", "/login"}) {
			assertFalse(SharingBackend.sameOrigin(origin, URI.create(invalid)));
		}
	}

	@Test void connectionLinksPreserveTicketsOnTheSelectedBackend() {
		String path = "/login?ticket=" + "a".repeat(43);
		URI production = URI.create("https://api.wsmoothie.com");
		assertEquals(production.resolve(path), SharingBackend.loginUri(production, path));
		assertEquals(production.resolve(path), SharingBackend.loginUri(production, "https://backend.wsmoothie.com" + path));
		assertEquals(production.resolve(path), SharingBackend.loginUri(production, production + path));
		URI dev = URI.create("http://127.0.0.1:18081");
		assertEquals(dev.resolve(path), SharingBackend.loginUri(dev, path));
		assertThrows(IllegalArgumentException.class, () -> SharingBackend.loginUri(dev, "https://backend.wsmoothie.com" + path));
	}

	@Test void connectionLinksRejectMissingTicketsAndUntrustedDestinations() {
		for (String link : new String[] {"", "/login", "/login?ticket=", "/login?ticket=short",
			"/unlink?ticket=" + "a".repeat(43), "https://other.example/login?ticket=" + "a".repeat(43),
			"//other.example/login?ticket=" + "a".repeat(43),
			"https://user@api.wsmoothie.com/login?ticket=" + "a".repeat(43),
			"/login?ticket=" + "a".repeat(43) + "#fragment"}) {
			assertThrows(IllegalArgumentException.class, () -> SharingBackend.loginUri(link), link);
		}
	}

	@Test void developmentTokensNeverReadOrClearProductionOrOtherEnvironments() {
		Path production = SharingBackend.authPath(config, SharingBackend.select(null, false));
		Path dev = SharingBackend.authPath(config, SharingBackend.select("https://dev.example", true));
		Path other = SharingBackend.authPath(config, SharingBackend.select("https://dev.example:8443", true));
		assertNotEquals(production, dev);
		assertNotEquals(dev, other);
		String token = "opaque-client-session-token-1234567890";
		assertTrue(new PatreonAuthStore(production).saveToken(token));
		assertEquals("", new PatreonAuthStore(dev).loadToken());
		assertTrue(new PatreonAuthStore(dev).saveToken(token + "dev"));
		new PatreonAuthStore(dev).clear();
		assertEquals(token, new PatreonAuthStore(production).loadToken());
		assertEquals("", new PatreonAuthStore(dev).loadToken());
	}
}
