package com.wwaypoints.client.sharing;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Standard HTTP encodings and conditional reads; no sharing rules or persisted cache. */
final class SharingHttpTransport {
	private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
		.followRedirects(HttpClient.Redirect.NEVER).build();
	private static final int MAX_RESPONSE_BYTES = 256 * 1024 * 1024; // API permits 200 folders of up to 1 MiB.
	private static final int MAX_CACHE_BYTES = 8 * 1024 * 1024;
	private static final int MAX_CACHE_ENTRY_BYTES = 2 * 1024 * 1024;
	private final URI base;
	private final SharingRetryBackoff backoff;
	/** Whether the launch check has cleared this release; tests that exercise the wire leave it open. */
	private final java.util.function.BooleanSupplier gate;
	private final Map<String, Cached> cache = new LinkedHashMap<>(8, 0.75f, true);
	private String account = "";
	private long generation;
	private int cacheBytes;

	SharingHttpTransport(URI base) { this(base, SharingRetryBackoff.SHARED); }
	SharingHttpTransport(URI base, SharingRetryBackoff backoff) { this(base, backoff, () -> true); }

	/** The transport the running mod uses: nothing is sent until the launch check has passed. */
	static SharingHttpTransport production(URI base) {
		return new SharingHttpTransport(base, SharingRetryBackoff.SHARED, SharingLaunchGate.SHARED::open);
	}

	SharingHttpTransport(URI base, SharingRetryBackoff backoff, java.util.function.BooleanSupplier gate) {
		// Fail loudly at construction rather than with a NullPointerException on
		// the first request. A null base here means a static initialiser ran in
		// the wrong order, which is invisible otherwise: every request fails
		// before it reaches the network and nothing appears in any server log.
		this.base = java.util.Objects.requireNonNull(base, "sharing transport base");
		this.backoff = backoff;
		this.gate = gate;
	}
	long retryAfterMillis(String token) { return backoff.remaining(base + "\u0000" + token); }
	void checkCooldown(String token) { backoff.check(base + "\u0000" + token); }

	static HttpClient httpClient() { return CLIENT; }

	static HttpRequest activityRequest(String token, String version, String minecraftVersion, String loader) {
		return activityRequest(token, version, minecraftVersion, loader, false);
	}

	static HttpRequest activityRequest(String token, String version, String minecraftVersion, String loader, boolean development) {
		if (token == null || token.isBlank() || ClientReleaseVersion.validated(version).isEmpty())
			throw new IllegalArgumentException("Verified session and packaged release are required");
		if (ClientReleaseVersion.validated(minecraftVersion).isEmpty()
			|| !("fabric".equals(loader) || "quilt".equals(loader) || "neoforge".equals(loader) || "forge".equals(loader)))
			throw new IllegalArgumentException("Known runtime Minecraft version and loader are required");
		String json = "{\"minecraft_version\":\"" + minecraftVersion + "\",\"loader\":\"" + loader + "\""
			+ (development ? ",\"development\":true" : "") + "}";
		return HttpRequest.newBuilder(SharingBackend.endpoint("/api/v1/client/activity"))
			.timeout(Duration.ofSeconds(12)).header("Authorization", "Bearer " + token)
			.header("X-WSmoothie-Client", "wWaypoints").header("X-WWaypoints-Version", version)
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)).build();
	}

	static CompletableFuture<Integer> reportActivity(String token, String version, String minecraftVersion, String loader) {
		return reportActivity(token, version, minecraftVersion, loader, false);
	}

	static CompletableFuture<Integer> reportActivity(String token, String version, String minecraftVersion, String loader, boolean development) {
		if (!SharingLaunchGate.SHARED.open()) return CompletableFuture.failedFuture(SharingLaunchGate.SHARED.closedError());
		var exchange = CLIENT.sendAsync(activityRequest(token, version, minecraftVersion, loader, development), HttpResponse.BodyHandlers.discarding());
		var result = exchange.thenApply(HttpResponse::statusCode);
		result.whenComplete((ignored, error) -> { if (result.isCancelled()) exchange.cancel(true); });
		return result;
	}

	/**
	 * Whether a request exists because somebody asked for it.
	 *
	 * The distinction matters only for the shared cooldown: background refreshes honour
	 * it, deliberate actions are allowed to ask anyway. See
	 * SharingRetryBackoff.begin.
	 *
	 * Reads wait behind backpressure, including pushed invalidations and explicit
	 * refreshes. Writes represent actions or actual state changes. Presence and
	 * one-time activity registration also honor the shared background cooldown.
	 */
	static boolean userInitiated(String path, String method) {
		if (!"POST".equals(method)) return false;
		String route = path == null ? "" : path;
		return !route.startsWith("presence") && !route.startsWith("client/activity") && !route.startsWith("one-time");
	}

	CompletableFuture<Response> request(String token, String path, String method, String json) {
		if (!gate.getAsBoolean()) return CompletableFuture.failedFuture(SharingLaunchGate.SHARED.closedError());
		final boolean respectCooldown = !userInitiated(path, method);
		final SharingRetryBackoff.Ticket ticket;
		try { ticket = backoff.begin(base + "\u0000" + token, respectCooldown); }
		catch (RuntimeException error) { return CompletableFuture.failedFuture(error); }
		long requestStartedAt = System.currentTimeMillis();
		final Cached previous;
		final long requestGeneration;
		synchronized (this) {
			if (!account.equals(token)) {
				account = token;
				generation++;
				cache.clear();
				cacheBytes = 0;
			}
			requestGeneration = generation;
			previous = "GET".equals(method) ? cache.get(path) : null;
		}
		return CompletableFuture.supplyAsync(() -> {
			HttpRequest.Builder request = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(12))
				.header("Authorization", "Bearer " + token).header("X-WSmoothie-Client", "wWaypoints")
				.header("X-WWaypoints-Format", "11")
				// Every sharing request reports the release. The backend's legacy
				// switch decides who to keep serving by this header, and a client
				// that does not send one is treated as pre-0.8.1, because 0.8.0
				// never sent it and that absence is the only signal there is.
				.header("X-WWaypoints-Version", ClientReleaseVersion.current())
				.header("Accept", "application/json").header("Accept-Encoding", "gzip");
			if (previous != null) request.header("If-None-Match", previous.etag());
			if (json == null) request.method(method, HttpRequest.BodyPublishers.noBody());
			else {
				Encoded encoded = encode(json);
				request.header("Content-Type", "application/json");
				if (encoded.compressed()) request.header("Content-Encoding", "gzip");
				request.method(method, HttpRequest.BodyPublishers.ofByteArray(encoded.bytes()));
			}
			return request.build();
		}).thenCompose(request -> {
			if (!gate.getAsBoolean()) return CompletableFuture.failedFuture(SharingLaunchGate.SHARED.closedError());
			backoff.validate(ticket);
			if (respectCooldown) backoff.check(ticket.key());
			return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream());
		})
			.thenCompose(response -> CompletableFuture.supplyAsync(() -> {
				try (InputStream body = response.body()) {
					if (!gate.getAsBoolean()) throw SharingLaunchGate.SHARED.closedError();
					if (response.statusCode() == SharingRetryBackoff.DEPRECATED) {
						String refusal = decode(body, response.headers().firstValue("Content-Encoding").orElse(""), MAX_RESPONSE_BYTES);
						backoff.response(ticket, response.statusCode(), response.headers().firstValue("Retry-After").orElse(""), refusal);
					}
					backoff.response(ticket, response.statusCode(), response.headers().firstValue("Retry-After").orElse(""));
					if (response.statusCode() == 304) {
						synchronized (this) {
							if (requestGeneration != generation || previous == null) throw new IOException("Sharing cache changed during request");
						}
						return responseMetadata(200, previous.body(), response, requestStartedAt);
					}
					String encoding = response.headers().firstValue("Content-Encoding").orElse("");
					String decoded = decode(body, encoding, MAX_RESPONSE_BYTES);
					if (!gate.getAsBoolean()) throw SharingLaunchGate.SHARED.closedError();
					String etag = response.headers().firstValue("ETag").orElse("");
					if ("GET".equals(method) && response.statusCode() == 200) {
						remember(path, etag, decoded, requestGeneration);
					}
					return responseMetadata(response.statusCode(), decoded, response, requestStartedAt);
				} catch (IOException error) {
					throw new CompletionException(error);
				}
			}).orTimeout(12, TimeUnit.SECONDS).whenComplete((ignored, error) -> {
				if (error != null) {
					try { response.body().close(); } catch (IOException ignoredClose) { }
				}
			})).exceptionally(error -> {
				backoff.failure(ticket, error);
				if (error instanceof CompletionException completion) throw completion;
				throw new CompletionException(error);
			});
	}

	private synchronized void remember(String path, String etag, String body, long requestGeneration) {
		if (requestGeneration != generation) return;
		Cached removed = cache.remove(path);
		if (removed != null) cacheBytes -= removed.bytes();
		// Conservatively account for UTF-16 String storage, including non-ASCII names.
		int bytes = body.length() * 2;
		if (etag.isBlank() || bytes > MAX_CACHE_ENTRY_BYTES) return;
		while (!cache.isEmpty() && (cache.size() >= 8 || cacheBytes + bytes > MAX_CACHE_BYTES)) {
			String oldest = cache.keySet().iterator().next();
			cacheBytes -= cache.remove(oldest).bytes();
		}
		cache.put(path, new Cached(etag, body, bytes));
		cacheBytes += bytes;
	}

	static Encoded encode(String json) {
		byte[] plain = json.getBytes(StandardCharsets.UTF_8);
		if (plain.length < 1_024) return new Encoded(plain, false);
		try {
			ByteArrayOutputStream output = new ByteArrayOutputStream();
			try (GZIPOutputStream gzip = new FastGzip(output)) {
				gzip.write(plain);
			}
			byte[] compressed = output.toByteArray();
			return compressed.length + 64 < plain.length ? new Encoded(compressed, true) : new Encoded(plain, false);
		} catch (IOException error) {
			throw new CompletionException(error);
		}
	}

	static String decode(InputStream body, String encoding, int limit) throws IOException {
		InputStream decoded;
		if (encoding.isEmpty() || "identity".equalsIgnoreCase(encoding)) decoded = body;
		else if ("gzip".equalsIgnoreCase(encoding)) decoded = new GZIPInputStream(body);
		else throw new IOException("Unsupported sharing response encoding");
		try (decoded) {
			byte[] bytes = decoded.readNBytes(limit + 1);
			if (bytes.length > limit) throw new IOException("Sharing response exceeds size limit");
			return new String(bytes, StandardCharsets.UTF_8);
		}
	}

	private static Response responseMetadata(int status, String body, HttpResponse<?> response, long startedAt) {
		return new Response(status, body, PartyPresenceObservations.decode(
			response.headers().firstValue("X-WWaypoints-Presence-Age").orElse(""), startedAt),
			PartyWarpClock.from(response.headers().firstValue("Date").orElse(""), startedAt, System.currentTimeMillis()));
	}

	record Response(int statusCode, String body, Map<String, Long> presenceObservedAt, PartyWarpClock warpClock) {
		Response(int statusCode, String body, Map<String, Long> presenceObservedAt) {
			this(statusCode, body, presenceObservedAt, PartyWarpClock.UNKNOWN);
		}
	}
	record Encoded(byte[] bytes, boolean compressed) { }
	private record Cached(String etag, String body, int bytes) { }

	private static final class FastGzip extends GZIPOutputStream {
		FastGzip(ByteArrayOutputStream output) throws IOException {
			super(output);
			def.setLevel(Deflater.BEST_SPEED);
		}
	}
}
