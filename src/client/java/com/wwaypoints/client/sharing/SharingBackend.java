package com.wwaypoints.client.sharing;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Launch-only backend selection. Installed clients always use production. */
final class SharingBackend {
	private static final URI PRODUCTION = URI.create("https://api.wsmoothie.com");
	private SharingBackend() {}

	private static final class Selected {
		private static final URI ORIGIN = configuredOrigin(System.getProperty("wwaypoints.backendUrl"));
	}

	static URI configuredOrigin(String override) {
		return configuredOrigin(override, SharingBackend::development);
	}

	static URI configuredOrigin(String override, BooleanSupplier environment) {
		// Ordinary requests also run in headless tools without an initialized loader.
		if (override == null || override.isBlank()) return PRODUCTION;
		boolean development;
		try {
			development = environment.getAsBoolean();
		} catch (RuntimeException | LinkageError unavailable) {
			// An explicitly isolated launch must never silently contact production.
			throw new IllegalStateException("Cannot verify development environment for backend override", unavailable);
		}
		return select(override, development);
	}

	private static boolean development() {
		//? if fabric
		return net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment();
		//? if !fabric
		//return false;
	}

	static URI origin() { return Selected.ORIGIN; }
	/**
	 * Every client route lives under /api/v3/. Callers keep naming the route they
	 * always have (/api/v1/sharing/, /api/v2/client/) and the version is applied
	 * here, once, so a route cannot be left on an older surface by mistake.
	 */
	static URI endpoint(String path) { return origin().resolve(apiPath(path)); }
	static String apiPath(String path) {
		if (path.startsWith("/api/v1/") || path.startsWith("/api/v2/")) return "/api/v3/" + path.substring("/api/v1/".length());
		return path;
	}
	static URI events() { return events(origin()); }
	static URI events(URI origin) { return socket(origin, "/api/v1/sharing/events"); }

	/** The v3 stream: the same signals as v2, plus the backend's pacing. */
	static URI stream() { return stream(origin()); }
	static URI stream(URI origin) { return socket(origin, "/api/v3/stream"); }

	/**
	 * The v2 stream. It carries the revision each signal refers to, so a client
	 * that already holds that revision can skip the read entirely rather than
	 * re-reading and being told nothing changed.
	 */
	static URI eventsV2() { return eventsV2(origin()); }
	static URI eventsV2(URI origin) { return socket(origin, "/api/v2/sharing/events"); }

	private static URI socket(URI origin, String path) {
		return URI.create(("https".equals(origin.getScheme()) ? "wss" : "ws")
			+ "://" + origin.getRawAuthority() + path);
	}

	static URI select(String override, boolean development) {
		if (!development || override == null || override.isBlank()) return PRODUCTION;
		URI uri = URI.create(override.trim());
		String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
		String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
		boolean loopback = host.equals("localhost") || host.equals("127.0.0.1") || host.equals("[::1]");
		if (!(scheme.equals("https") || scheme.equals("http") && loopback)
			|| host.isEmpty() || uri.getRawUserInfo() != null || uri.getRawQuery() != null
			|| uri.getRawFragment() != null || !(uri.getRawPath().isEmpty() || uri.getRawPath().equals("/"))
			|| uri.getPort() == 0 || uri.getPort() > 65535) {
			throw new IllegalArgumentException("Development backend must be an HTTPS origin or an HTTP loopback origin");
		}
		int port = uri.getPort();
		if (port == (scheme.equals("https") ? 443 : 80)) port = -1;
		return URI.create(scheme + "://" + host + (port < 0 ? "" : ":" + port));
	}

	static boolean allowsLogin(URI uri) { return sameOrigin(origin(), uri); }
	/** Keep launch tickets on the selected backend, including during the production hostname migration. */
	static URI loginUri(String link) { return loginUri(origin(), link); }
	static URI loginUri(URI origin, String link) {
		URI uri = URI.create(link);
		if (sameOrigin(PRODUCTION, origin) && sameOrigin(URI.create("https://backend.wsmoothie.com"), uri)) {
			uri = origin.resolve(uri.getRawPath() + "?" + uri.getRawQuery());
		} else {
			uri = origin.resolve(uri);
		}
		if (!sameOrigin(origin, uri) || !"/login".equals(uri.getRawPath()) || uri.getRawFragment() != null
			|| uri.getRawQuery() == null || !uri.getRawQuery().matches("ticket=[A-Za-z0-9_-]{32,128}")) {
			throw new IllegalArgumentException("Invalid Patreon connection link");
		}
		return uri;
	}
	static boolean sameOrigin(URI origin, URI uri) {
		if (uri == null || uri.getRawUserInfo() != null || uri.getHost() == null) return false;
		return origin.getScheme().equalsIgnoreCase(uri.getScheme())
			&& origin.getHost().equalsIgnoreCase(uri.getHost()) && port(origin) == port(uri);
	}
	private static int port(URI uri) {
		return uri.getPort() >= 0 ? uri.getPort() : ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80);
	}

	static Path authPath(Path configFolder) { return authPath(configFolder, origin()); }
	static Path authPath(Path configFolder, URI origin) {
		if (PRODUCTION.equals(origin)) return configFolder.resolve("wwaypoints-sharing.json");
		try {
			String key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
				.digest(origin.toString().getBytes(StandardCharsets.UTF_8)));
			return configFolder.resolve("wwaypoints-sharing-dev").resolve(key + ".json");
		} catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException(impossible);
		}
	}
}
